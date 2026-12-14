package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiCoachUiState
import com.example.ai.SscLocalAttemptSummary
import com.example.ai.getAppCheckStatus
import com.example.ai.setUseDeviceDebugTokenMode
import com.example.ai.testAppCheckToken
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HtmlAiCoachSheet(
    documentTitle: String,
    telemetry: SscLocalAttemptSummary,
    aiState: AiCoachUiState,
    onAnalyzeAttempts: () -> Unit,
    onGenerateChapterFacts: (subjectName: String, chapterName: String) -> Unit,
    onAskQuestion: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var askInput by remember { mutableStateOf("") }
    var topicSubject by remember { mutableStateOf("अर्थव्यवस्था / पर्यावरण") }
    var topicChapter by remember { mutableStateOf("") }
    var appCheckStatus by remember { mutableStateOf(getAppCheckStatus(context)) }
    var appCheckTestMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Gemini AI Study Coach",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = documentTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                AssistChip(
                    onClick = onAnalyzeAttempts,
                    label = { Text("Day ${telemetry.activeDay}") }
                )
            }

            // Live Progress & Attempt Bars
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Attempt Accuracy",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (telemetry.attemptsCount > 0) {
                                "${telemetry.accuracyPercent}% (${telemetry.correctCount}/${telemetry.attemptsCount})"
                            } else {
                                "No quiz attempts yet"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (telemetry.accuracyPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatBadgeChip("Mastered: ${telemetry.masteredCount}", Color(0xFF158062))
                        StatBadgeChip("Weak: ${telemetry.weakCount}", Color(0xFFD94E34))
                        StatBadgeChip("Read: ${telemetry.readCount}", MaterialTheme.colorScheme.primary)
                        StatBadgeChip("⭐ ${telemetry.bookmarkCount}", Color(0xFFD98A1A))
                    }
                }
            }

            // Primary AI Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAnalyzeAttempts,
                    enabled = aiState !is AiCoachUiState.Loading,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_analyze_attempts_button")
                ) {
                    Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Weak / Easy Suggest")
                }
                OutlinedButton(
                    onClick = {
                        val chap = topicChapter.trim().ifBlank { "High-Yield NCERT & PYQ Lines" }
                        onGenerateChapterFacts(topicSubject.trim().ifBlank { "SSC GS" }, chap)
                    },
                    enabled = aiState !is AiCoachUiState.Loading,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_generate_line_facts_button")
                ) {
                    Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Line-by-Line Facts")
                }
            }

            // Custom Chapter Input for Line-by-Line Facts & Extra MCQs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = topicSubject,
                    onValueChange = { topicSubject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.weight(0.42f)
                )
                OutlinedTextField(
                    value = topicChapter,
                    onValueChange = { topicChapter = it },
                    label = { Text("Chapter / Line topic") },
                    placeholder = { Text("e.g., पंचवर्षीय योजना") },
                    singleLine = true,
                    modifier = Modifier.weight(0.58f)
                )
            }

            // Ask Gemini Question Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = askInput,
                    onValueChange = { askInput = it },
                    placeholder = { Text("Koi bhi sawal ya topic Hindi/Hinglish mein poochhein...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_ask_input")
                )
                IconButton(
                    onClick = {
                        val q = askInput.trim()
                        if (q.isNotEmpty()) {
                            onAskQuestion(q)
                            askInput = ""
                        }
                    },
                    enabled = askInput.isNotBlank() && aiState !is AiCoachUiState.Loading
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to Gemini")
                }
            }

            HorizontalDivider()

            // AI Output Area
            when (aiState) {
                is AiCoachUiState.Idle -> {
                    Text(
                        text = "Tap 'Weak / Easy Suggest' to analyze your attempts, or 'Line-by-Line Facts' to generate extra line-by-line revision facts and MCQs for any chapter using inbuilt Gemini AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is AiCoachUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        Text(
                            text = "Gemini AI is analyzing your progress...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                is AiCoachUiState.Streaming -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Generating...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = aiState.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                is AiCoachUiState.CoachReady -> {
                    val r = aiState.report
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Smart Analysis",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ) {
                                    Text(
                                        text = r.readinessLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(text = r.coachSummary, style = MaterialTheme.typography.bodyMedium)

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("Weak Focus", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text(r.weakFocus, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF158062).copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = Color(0xFF158062), modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("Easy / Quick Boost", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text(r.easyWins, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }

                            if (r.actionSteps.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Next Action Plan", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    r.actionSteps.forEach { step ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                            Text(step, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                is AiCoachUiState.LineFactsReady -> {
                    val pack = aiState.pack
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "${pack.subjectName} › ${pack.chapterName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("Line-by-Line Revision Facts (${pack.lineFacts.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            pack.lineFacts.forEachIndexed { idx, fact ->
                                Text(
                                    text = "${idx + 1}. $fact",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (pack.mcqs.isNotEmpty()) {
                                HorizontalDivider()
                                Text("Generated Line-Based MCQs (${pack.mcqs.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                pack.mcqs.forEachIndexed { idx, mcq ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Q${idx + 1}. ${mcq.prompt}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            Text("✅ ${mcq.options.firstOrNull().orEmpty()}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF158062), fontWeight = FontWeight.Bold)
                                            if (mcq.explanation.isNotBlank()) {
                                                Text(mcq.explanation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                is AiCoachUiState.TextReady -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(aiState.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(aiState.answerText, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                is AiCoachUiState.Error -> {
                    val isAppCheckIssue = aiState.message.contains("app check", ignoreCase = true) ||
                        aiState.message.contains("403", ignoreCase = true) ||
                        aiState.message.contains("attestation", ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(
                                    text = "Gemini AI Error",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            if (isAppCheckIssue && appCheckStatus.firebaseInitialized) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Device Debug Token Setup (${appCheckStatus.providerLabel})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (!appCheckStatus.useDeviceDebugToken) {
                                            OutlinedButton(
                                                onClick = {
                                                    appCheckStatus = setUseDeviceDebugTokenMode(context, true)
                                                    appCheckTestMsg = "Device Debug Token mode enabled. Register the UUID below in Firebase App Check, then tap Retry."
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("enable_device_debug_token_button")
                                            ) {
                                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Switch to Device Debug Token")
                                            }
                                        }
                                        if (appCheckStatus.deviceDebugToken.isNotBlank()) {
                                            SelectionContainer {
                                                Text(
                                                    text = appCheckStatus.deviceDebugToken,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        clipboardManager.setText(AnnotatedString(appCheckStatus.deviceDebugToken))
                                                        Toast.makeText(context, "Debug token copied", Toast.LENGTH_SHORT).show()
                                                    },
                                                    modifier = Modifier.testTag("copy_debug_token_button")
                                                ) {
                                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Copy Token")
                                                }
                                                if (appCheckStatus.projectId.isNotBlank()) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            val url = "https://console.firebase.google.com/project/${appCheckStatus.projectId}/appcheck/apps"
                                                            runCatching {
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                            }
                                                        }
                                                    ) {
                                                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Open Firebase App Check")
                                                    }
                                                }
                                                TextButton(
                                                    onClick = {
                                                        scope.launch {
                                                            val res = testAppCheckToken(context)
                                                            appCheckTestMsg = res.fold(
                                                                onSuccess = { tok -> "App Check token obtained (${tok.take(12)}...)." },
                                                                onFailure = { exc -> "App Check check failed: ${exc.localizedMessage}" }
                                                            )
                                                        }
                                                    }
                                                ) {
                                                    Text("Test Token")
                                                }
                                            }
                                        }
                                        if (appCheckTestMsg != null) {
                                            Text(
                                                text = appCheckTestMsg.orEmpty(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            TextButton(onClick = onAnalyzeAttempts) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun StatBadgeChip(label: String, tint: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
