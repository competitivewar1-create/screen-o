package com.example.ui.ssc.naya

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel

@Composable
fun NayaAiTutorScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val isEn = state.lang == "en"
    var topicInput by remember { mutableStateOf("") }
    var chatInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NayaTokens.Bg),
    ) {
        NayaFilterStrip(
            options = listOf(
                "0" to (if (isEn) "Plan" else "योजना"),
                "1" to (if (isEn) "Maker" else "टेस्ट बनाएँ"),
                "2" to (if (isEn) "Ask" else "पूछें"),
            ),
            selectedKey = state.aiTutorTab.coerceIn(0, 2).toString(),
            onSelect = { viewModel.setAiTutorTab(it.toIntOrNull() ?: 0) },
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
        )
        NayaRule()

        when (state.aiTutorTab.coerceIn(0, 2)) {
            0 -> {
                val plan = state.progress.aiPlan
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item {
                        Text(
                            text = if (isEn) "Daily Study Plan" else "आज की अध्ययन योजना",
                            color = NayaTokens.Ink,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(10.dp))
                        NayaPrimaryButton(
                            text = if (state.isGeneratingPlan) {
                                if (isEn) "Preparing plan..." else "योजना बन रही है..."
                            } else {
                                if (isEn) "Generate Today's Plan" else "नई योजना बनाएँ"
                            },
                            enabled = !state.isGeneratingPlan,
                            onClick = viewModel::generateDailyPlan,
                        )
                    }
                    state.aiGlobalError?.let { err ->
                        item {
                            NayaExplainNote(
                                label = if (isEn) "Notice" else "सूचना",
                                body = err,
                                accentColor = NayaTokens.Danger,
                            )
                        }
                    }
                    if (plan != null) {
                        item {
                            NayaExplainNote(
                                label = if (isEn) "Focus" else "मुख्य सलाह",
                                body = listOf(plan.greeting, plan.focusReason).filter { it.isNotBlank() }.joinToString("\n\n"),
                            )
                        }
                        itemsIndexed(plan.blocks, key = { i, b -> "naya_pb_${i}_${b.label}" }) { i, b ->
                            NayaListRow(
                                leadingIndex = (i + 1).toString().padStart(2, '0'),
                                title = b.label,
                                subtitle = b.goal.ifBlank { b.chapterHint },
                                meta = "${b.minutes}m",
                                onClick = {
                                    if (b.subjectIndex >= 0) viewModel.openSubject(b.subjectIndex)
                                },
                            )
                        }
                    }
                }
            }
            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item {
                        Text(
                            text = if (isEn) "AI Test Maker" else "AI से नया टेस्ट बनाएँ",
                            color = NayaTokens.Ink,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            value = topicInput,
                            onValueChange = { topicInput = it },
                            placeholder = {
                                Text(
                                    if (isEn) "Topic (e.g. Fundamental Rights)" else "विषय लिखें (जैसे मौलिक अधिकार)",
                                    color = NayaTokens.InkFaint,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(6.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = NayaTokens.Surface,
                                unfocusedContainerColor = NayaTokens.Surface,
                                focusedBorderColor = NayaTokens.Saffron,
                                unfocusedBorderColor = NayaTokens.Hairline,
                                focusedTextColor = NayaTokens.Ink,
                                unfocusedTextColor = NayaTokens.Ink,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(14.dp))
                        NayaPrimaryButton(
                            text = if (state.isGeneratingTest) {
                                if (isEn) "Creating test..." else "टेस्ट बन रहा है..."
                            } else {
                                if (isEn) "Create 10-Question Test" else "10 प्रश्नों का टेस्ट बनाएँ"
                            },
                            enabled = !state.isGeneratingTest && topicInput.isNotBlank(),
                            onClick = { viewModel.generateCustomAiTest(-1, topicInput.trim(), "Medium", 10) },
                        )
                    }
                    if (state.progress.aiCustomTests.isNotEmpty()) {
                        item {
                            NayaSectionLabel(if (isEn) "Saved AI Tests" else "बनाए गए टेस्ट")
                            Spacer(Modifier.height(6.dp))
                            NayaRule()
                        }
                        itemsIndexed(state.progress.aiCustomTests, key = { i, t -> "naya_at_${i}_${t.id}" }) { _, test ->
                            NayaListRow(
                                title = test.title,
                                subtitle = test.topic,
                                meta = "${test.mcqs.size}",
                                metaAccent = true,
                                onClick = { viewModel.launchCustomAiTest(test) },
                            )
                        }
                    }
                }
            }
            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (state.progress.aiChat.isEmpty()) {
                            item {
                                NayaEmptyState(
                                    title = if (isEn) "Ask anything" else "कुछ भी पूछें",
                                    subtitle = if (isEn) "Doubts, memory tricks, or quick revision."
                                    else "किसी भी प्रश्न, नियम या याद रखने की ट्रिक के बारे में पूछें।",
                                )
                            }
                        } else {
                            itemsIndexed(state.progress.aiChat, key = { i, m -> "naya_cm_${i}_${m.ts}" }) { _, msg ->
                                NayaExplainNote(
                                    label = if (msg.role == "user") (if (isEn) "You" else "आप") else "AI",
                                    body = msg.text,
                                    accentColor = if (msg.role == "user") NayaTokens.InkFaint else NayaTokens.Saffron,
                                )
                            }
                        }
                    }
                    NayaRule()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            placeholder = {
                                Text(
                                    if (isEn) "Type your question..." else "अपना सवाल लिखें...",
                                    color = NayaTokens.InkFaint,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(6.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = NayaTokens.Surface,
                                unfocusedContainerColor = NayaTokens.Surface,
                                focusedBorderColor = NayaTokens.Saffron,
                                unfocusedBorderColor = NayaTokens.Hairline,
                                focusedTextColor = NayaTokens.Ink,
                                unfocusedTextColor = NayaTokens.Ink,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        NayaGhostButton(
                            text = if (state.isChatting) "..." else (if (isEn) "Send" else "भेजें"),
                            accent = true,
                            enabled = !state.isChatting && chatInput.isNotBlank(),
                            onClick = {
                                val text = chatInput.trim()
                                chatInput = ""
                                viewModel.sendChatMessage(text)
                            },
                        )
                    }
                }
            }
        }
    }
}
