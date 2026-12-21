package com.example.ui.ssc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ssc.SscSubScreen
import com.example.ui.theme.StudioSage
import com.example.ui.theme.TerracottaSecondary
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SscFixesScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val bank = state.bank ?: return
    val pack = state.progress.fixPack

    if (pack == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Abhi koi Fix Report Card nahi hai", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "100-Marks Test complete karein, galat aur skipped sawaalon ka dedicated Fix Card yahin banega!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { viewModel.navigateTo(SscSubScreen.DIAG_SETUP) }) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Take 100-Marks Test")
                }
            }
        }
        return
    }

    var filter by remember { mutableStateOf("pending") }
    val filteredItems = pack.items.filter { it ->
        when (filter) {
            "pending" -> !it.fixed
            "fixed" -> it.fixed
            "wrong" -> !it.fixed && it.origStatus == "bad"
            "skip" -> !it.fixed && it.origStatus == "skip"
            "gk" -> !it.fixed && !it.isComp
            "comp" -> !it.fixed && it.isComp
            else -> true
        }
    }

    // Chapter-wise pending counts
    val chapterBoard = remember(pack, bank) {
        pack.items
            .filter { !it.fixed }
            .groupBy { it.si to it.gi }
            .map { (pair, list) ->
                val sName = bank.subjects.getOrNull(pair.first)?.name ?: "Subject"
                val cName = bank.subjects.getOrNull(pair.first)?.chapters?.getOrNull(pair.second)?.name ?: "Chapter"
                Triple(pair, "$sName › $cName", list.size)
            }
            .sortedByDescending { it.third }
            .take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Fix Progress Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Latest Test Fix Report Card", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Score ${pack.score}/100 • ${(pack.progressFraction * 100).toInt()}% Fixed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = viewModel::rebuildFixesFromLatest) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh from latest test")
                        }
                    }

                    LinearProgressIndicator(
                        progress = { pack.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = StudioSage,
                        trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        FixKpi("Pending", pack.pendingCount.toString(), TerracottaSecondary)
                        FixKpi("Fixed", pack.fixedCount.toString(), StudioSage)
                        FixKpi("Wrong", pack.wrongPending.toString(), TerracottaSecondary)
                        FixKpi("Skip", pack.skipPending.toString(), MaterialTheme.colorScheme.primary)
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { viewModel.launchFixQuiz("all") },
                            shape = RoundedCornerShape(12.dp),
                            enabled = pack.pendingCount > 0,
                            modifier = Modifier.testTag("fix_quiz_all_btn")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Fix All (${pack.pendingCount})")
                        }
                        OutlinedButton(onClick = { viewModel.launchFixQuiz("wrong") }, enabled = pack.wrongPending > 0, shape = RoundedCornerShape(12.dp)) {
                            Text("Wrong (${pack.wrongPending})")
                        }
                        OutlinedButton(onClick = { viewModel.launchFixQuiz("skip") }, enabled = pack.skipPending > 0, shape = RoundedCornerShape(12.dp)) {
                            Text("Skip (${pack.skipPending})")
                        }
                        if (pack.gkPending > 0) {
                            OutlinedButton(onClick = { viewModel.launchFixQuiz("gk") }, shape = RoundedCornerShape(12.dp)) {
                                Text("GK (${pack.gkPending})")
                            }
                        }
                        if (pack.compPending > 0) {
                            OutlinedButton(onClick = { viewModel.launchFixQuiz("comp") }, shape = RoundedCornerShape(12.dp)) {
                                Text("Comp (${pack.compPending})")
                            }
                        }
                    }
                }
            }
        }

        // AI Action Checklist
        if (pack.tasks.isNotEmpty()) {
            item {
                Text(
                    "AI Action Checklist (${pack.doneTasksCount}/${pack.tasks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(pack.tasks, key = { it.tid }) { task ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (task.done) StudioSage.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { viewModel.toggleFixTask(task.tid) }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(checked = task.done, onCheckedChange = { viewModel.toggleFixTask(task.tid) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${task.priority} • ${task.topic}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            if (task.how.isNotBlank()) {
                                Text(task.how, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Chapter-wise Fix Board
        if (chapterBoard.isNotEmpty()) {
            item {
                Text("Chapter-wise Pending Board", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(chapterBoard, key = { "cb_${it.first.first}_${it.first.second}" }) { (pair, title, cnt) ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { viewModel.openChapterReader(pair.first, pair.second) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("$cnt left", style = MaterialTheme.typography.labelMedium, color = TerracottaSecondary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Ready-to-Fix Filter Chips
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(selected = filter == "pending", onClick = { filter = "pending" }, label = { Text("Pending (${pack.pendingCount})") })
                FilterChip(selected = filter == "fixed", onClick = { filter = "fixed" }, label = { Text("Fixed (${pack.fixedCount})") })
                FilterChip(selected = filter == "wrong", onClick = { filter = "wrong" }, label = { Text("Wrong") })
                FilterChip(selected = filter == "skip", onClick = { filter = "skip" }, label = { Text("Skip") })
                FilterChip(selected = filter == "all", onClick = { filter = "all" }, label = { Text("All (${pack.totalItems})") })
            }
        }

        // Question Fix Items
        items(filteredItems, key = { it.id }) { fi ->
            val rawQ = bank.byId[fi.id] ?: return@items
            val q = viewModel.getDisplayQuestion(rawQ)
            val depth = state.aiExplainActiveDepth[q.id] ?: "simple"
            val cache = state.progress.aiExplainCache[q.id]

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (fi.fixed) StudioSage.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (fi.fixed) StudioSage.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = (if (fi.isComp) "Computer" else "GK") + " • " + (if (fi.origStatus == "bad") "Wrong" else "Skipped"),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (fi.origStatus == "bad") TerracottaSecondary else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            val secPrompt = viewModel.getSecondaryPrompt(q.id, q.prompt)
                            val hasPair = viewModel.hasPairedLanguage(q.id)
                            Text(q.prompt, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            if (secPrompt != null) {
                                Text(secPrompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else if (!hasPair) {
                                SscTranslatePill(
                                    label = "HI / EN",
                                    isTranslating = q.id in state.translatingIds,
                                    onClick = { viewModel.translateQuestionById(q.id) }
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.toggleFixItem(fi.id) },
                            modifier = Modifier.testTag("fix_toggle_${fi.id}")
                        ) {
                            Icon(
                                imageVector = if (fi.fixed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (fi.fixed) "Fixed" else "Mark fixed",
                                tint = if (fi.fixed) StudioSage else MaterialTheme.colorScheme.outline
                            )
                        }
                    }

                    Text("✓ ${q.correctAnswer}", style = MaterialTheme.typography.bodySmall, color = StudioSage, fontWeight = FontWeight.SemiBold)

                    val secExp = viewModel.getSecondaryExplanation(q.id, listOf(q.explanation, q.detail).filter(String::isNotBlank).joinToString(" • "))
                    SscAiExplainPanel(
                        qid = q.id,
                        activeDepth = depth,
                        cachedSimple = cache?.get("simple"),
                        cachedDeep = cache?.get("deep"),
                        isLoadingSimple = "${q.id}:simple" in state.aiExplainLoadingIds,
                        isLoadingDeep = "${q.id}:deep" in state.aiExplainLoadingIds,
                        errorMsg = state.aiExplainErrors[q.id],
                        onRequestExplain = { d, f -> viewModel.requestAiExplainForBankQuestion(rawQ, d, f) },
                        preloadedExplanation = q.explanation,
                        preloadedDetail = q.detail,
                        preloadedExtra = q.extra,
                        correctAnswer = q.correctAnswer,
                        secondaryExplanation = secExp,
                        topicTag = q.topicTag,
                        level = q.level,
                        currentLink = viewModel.currentLinkFor(q.subjectIndex, q.currentLink, q.isComp),
                        smartHook = viewModel.smartHookFor(q.prompt, q.level, q.subjectIndex, q.isComp),
                        relatedFacts = remember(q.id, state.lang) { viewModel.getRelatedFacts(q.subjectIndex, q.chapterIndex, q.id, 2) },
                        onRequestNtpcUpgrade = { viewModel.upgradeQuestionToNtpc2026(rawQ) },
                        isUpgradingNtpc = q.id in state.ntpcUpgradingIds,
                        ntpcMcq = state.ntpcUpgradedMcqs[q.id],
                        ntpcError = state.ntpcUpgradeErrors[q.id],
                        isSavedInQuiz = viewModel.isAiMcqSavedInQuiz(q.id, state.ntpcUpgradedMcqs[q.id]),
                        onSaveToQuiz = {
                            state.ntpcUpgradedMcqs[q.id]?.let { mcq ->
                                viewModel.saveAiMcqToQuizBank(q.id, q.subjectIndex, q.chapterIndex, q.isComp, mcq)
                            }
                        },
                        onRemoveSavedFromQuiz = {
                            viewModel.removeSavedAiQuestionBySource(q.id, state.ntpcUpgradedMcqs[q.id])
                        },
                    )
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun FixKpi(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
