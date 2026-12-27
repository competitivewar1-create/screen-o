package com.example.ui.cgl

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cgl.CglStateSnapshot
import com.example.data.cgl.CglVocabEntry
import com.example.data.cgl.cglTodayIso

@Composable
fun CglVocabRevisionScreen(
    state: CglStateSnapshot,
    onAddOrUpdateVocab: (CglVocabEntry) -> Unit,
    onDeleteVocab: (String) -> Unit,
    onToggleDifficult: (String) -> Unit,
    onReviewVocab: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { cglTodayIso() }
    var tab by remember { mutableIntStateOf(0) } // 0 = Register, 1 = Flashcards (1/3/7/15d), 2 = Quiz
    var onlyDifficult by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var cardIdx by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var quizIdx by remember { mutableIntStateOf(0) }
    var quizFeedback by remember { mutableStateOf<String?>(null) }

    val dueList = remember(state.vocabEntries, today) {
        state.vocabEntries.filter { it.nextReviewIso <= today }
    }
    val registerList = remember(state.vocabEntries, onlyDifficult) {
        if (onlyDifficult) state.vocabEntries.filter { it.isDifficult } else state.vocabEntries
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CglColors.Bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = CglColors.Text)
                    }
                    Column {
                        Text("GK Revision & Facts", color = CglColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("1d · 3d · 7d · 15d spaced repetition", color = CglColors.TextMuted, fontSize = 12.sp)
                    }
                }
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add GK Fact", tint = CglColors.Primary)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CglChip("Register (${state.vocabEntries.size})", selected = tab == 0, onClick = { tab = 0 }, modifier = Modifier.weight(1f))
                CglChip("Due (${dueList.size})", selected = tab == 1, accent = CglColors.Secondary, onClick = { tab = 1; revealed = false }, modifier = Modifier.weight(1f))
                CglChip("Quiz", selected = tab == 2, accent = CglColors.Success, onClick = { tab = 2; quizFeedback = null }, modifier = Modifier.weight(1f))
            }
        }

        when (tab) {
            0 -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CglChip("All Facts", selected = !onlyDifficult, onClick = { onlyDifficult = false })
                        CglChip("Difficult", selected = onlyDifficult, accent = CglColors.Warning, onClick = { onlyDifficult = true })
                    }
                }
                if (registerList.isEmpty()) {
                    item {
                        CglGlassCard {
                            CglEmptyState(
                                title = "Fact register is empty",
                                subtitle = "Add Articles, years, Science facts, Railway GK & PYQ notes with tricks. Reviews auto-schedule at 1d, 3d, 7d, and 15d.",
                                icon = Icons.Rounded.MenuBook,
                                actionLabel = "Add First Fact",
                                onAction = { showAddDialog = true },
                            )
                        }
                    }
                } else {
                    items(registerList, key = { it.id }) { v ->
                        CglGlassCard(accent = if (v.isDifficult) CglColors.Warning else CglColors.Primary, contentPadding = 14.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(v.word, color = CglColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                        CglBadge(v.intervalLabel, CglColors.Secondary)
                                    }
                                    if (v.hindiMeaning.isNotBlank()) Text("हिन्दी: ${v.hindiMeaning}", color = CglColors.Warning, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    if (v.englishMeaning.isNotBlank()) Text(v.englishMeaning, color = CglColors.Text, fontSize = 13.sp)
                                    if (v.example.isNotBlank()) Text("\"${v.example}\"", color = CglColors.TextMuted, fontSize = 12.sp)
                                    if (v.mnemonic.isNotBlank()) Text("Mnemonic: ${v.mnemonic}", color = CglColors.Success, fontSize = 12.sp)
                                    Text("Next review: ${v.nextReviewIso}", color = CglColors.TextDim, fontSize = 11.sp)
                                }
                                IconButton(onClick = { onToggleDifficult(v.id) }) {
                                    Icon(
                                        imageVector = if (v.isDifficult) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = "Mark Difficult",
                                        tint = if (v.isDifficult) CglColors.Warning else CglColors.TextMuted,
                                    )
                                }
                                IconButton(onClick = { onDeleteVocab(v.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = CglColors.TextDim, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                val deck = dueList.ifEmpty { state.vocabEntries }
                if (deck.isEmpty()) {
                    item { CglGlassCard { CglEmptyState("No flashcards yet", "Add GK facts in Register to unlock spaced flashcards.") } }
                } else {
                    val cur = deck[cardIdx % deck.size]
                    item {
                        CglGlassCard(
                            accent = CglColors.Secondary,
                            highlighted = true,
                            onClick = { revealed = !revealed },
                            contentPadding = 24.dp,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CglBadge("Interval ${cur.intervalLabel} · Card ${(cardIdx % deck.size) + 1}/${deck.size}", CglColors.Secondary)
                                Text(cur.word, color = CglColors.Text, fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                                if (revealed) {
                                    if (cur.hindiMeaning.isNotBlank()) Text(cur.hindiMeaning, color = CglColors.Warning, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    if (cur.englishMeaning.isNotBlank()) Text(cur.englishMeaning, color = CglColors.Text, fontSize = 15.sp, textAlign = TextAlign.Center)
                                    if (cur.mnemonic.isNotBlank()) Text("Mnemonic: ${cur.mnemonic}", color = CglColors.Success, fontSize = 13.sp)
                                    if (cur.example.isNotBlank()) Text("\"${cur.example}\"", color = CglColors.TextMuted, fontSize = 12.5.sp, textAlign = TextAlign.Center)
                                } else {
                                    Text("Tap card to reveal answer & trick", color = CglColors.TextMuted, fontSize = 13.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    onReviewVocab(cur.id, false)
                                    revealed = false
                                    cardIdx++
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CglColors.Danger, contentColor = Color.White),
                                modifier = Modifier.weight(1f),
                            ) { Text("Again (1d)") }
                            Button(
                                onClick = {
                                    onReviewVocab(cur.id, true)
                                    revealed = false
                                    cardIdx++
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CglColors.Success, contentColor = Color.White),
                                modifier = Modifier.weight(1f),
                            ) { Text("Got It (+Step)") }
                        }
                    }
                }
            }

            2 -> {
                if (state.vocabEntries.size < 4) {
                    item {
                        CglGlassCard {
                            CglEmptyState(
                                "Need at least 4 facts for Quiz",
                                "Add ${4 - state.vocabEntries.size} more GK fact cards to generate automatic 4-option revision quizzes.",
                                actionLabel = "Add Fact",
                                onAction = { showAddDialog = true },
                            )
                        }
                    }
                } else {
                    val cur = state.vocabEntries[quizIdx % state.vocabEntries.size]
                    item(key = "vocab_quiz_${cur.id}_$quizIdx") {
                        val options = remember(cur.id, state.vocabEntries.size) {
                            val distractors = state.vocabEntries.filter { it.id != cur.id }.shuffled().take(3)
                            (listOf(cur) + distractors).shuffled()
                        }
                        CglGlassCard(accent = CglColors.Success, contentPadding = 18.dp) {
                            Text("Recall the key fact for:", color = CglColors.TextMuted, fontSize = 12.5.sp)
                            Text(cur.word, color = CglColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Black)
                            options.forEach { opt ->
                                val meaning = opt.hindiMeaning.ifBlank { opt.englishMeaning }.ifBlank { opt.word }
                                CglGlassCard(
                                    contentPadding = 12.dp,
                                    onClick = {
                                        val ok = opt.id == cur.id
                                        onReviewVocab(cur.id, ok)
                                        quizFeedback = if (ok) "Correct! '${cur.word}' scheduled further ahead." else "Not quite — correct: ${cur.hindiMeaning.ifBlank { cur.englishMeaning }}"
                                    },
                                ) {
                                    Text(meaning, color = CglColors.Text, fontSize = 14.sp)
                                }
                            }
                            if (quizFeedback != null) {
                                Text(quizFeedback!!, color = CglColors.Warning, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                CglChip("Next Fact →", selected = true, onClick = { quizIdx++; quizFeedback = null })
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var word by remember { mutableStateOf("") }
        var hindi by remember { mutableStateOf("") }
        var eng by remember { mutableStateOf("") }
        var ex by remember { mutableStateOf("") }
        var mnem by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = CglColors.Surface,
            title = { Text("Add GK Fact Card", color = CglColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(word, { word = it }, label = { Text("Term / Article / Year / Topic") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(hindi, { hindi = it }, label = { Text("Hindi Answer / Fact") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(eng, { eng = it }, label = { Text("Short Detail / Key Fact") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ex, { ex = it }, label = { Text("Context / PYQ Note") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(mnem, { mnem = it }, label = { Text("Memory Trick / Mnemonic") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (word.isNotBlank() && (hindi.isNotBlank() || eng.isNotBlank())) {
                        onAddOrUpdateVocab(
                            CglVocabEntry(
                                word = word.trim(),
                                hindiMeaning = hindi.trim(),
                                englishMeaning = eng.trim(),
                                example = ex.trim(),
                                mnemonic = mnem.trim(),
                            )
                        )
                        showAddDialog = false
                    }
                }) { Text("Save", color = CglColors.Primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = CglColors.TextMuted) } },
        )
    }
}
