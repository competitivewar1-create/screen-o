package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.SscTutorUiState
import com.example.viewmodel.SscTutorViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SafarCustomQuizBuilderScreen(
    state: SscTutorUiState,
    viewModel: SscTutorViewModel,
) {
    val zoom = LocalSafarZoom.current
    val bank = state.bank
    val cfg = state.customQuizCfg
    val isEn = state.lang == "en"

    var subjectSearch by remember { mutableStateOf("") }
    var showAllChapters by remember { mutableStateOf(false) }
    var customCountDraft by remember(cfg.count) {
        mutableStateOf(
            if (cfg.count > 0 && cfg.count !in setOf(10, 20, 30, 50, 100)) cfg.count.toString() else ""
        )
    }

    val matchingQuestions = remember(bank, cfg, state.progress) {
        viewModel.getCustomQuizCandidates()
    }
    val matchingCount = matchingQuestions.size
    val effectiveCount = when {
        matchingCount == 0 -> 0
        cfg.count <= 0 -> matchingCount
        else -> cfg.count.coerceIn(1, matchingCount)
    }
    val etaLabel = remember(effectiveCount) { formatSafarEta(effectiveCount * 20) }

    // Subjects visible under selected examSource + search filter
    val sourceSubjects = remember(bank, cfg.examSource, subjectSearch) {
        if (bank == null) emptyList()
        else {
            val q = subjectSearch.trim()
            bank.subjects.mapNotNull { subj ->
                val qs = bank.bySubject.getOrNull(subj.index).orEmpty()
                val matchCount = qs.count { viewModel.matchesCustomExamSource(it, subj, cfg.examSource) }
                if (matchCount == 0) return@mapNotNull null
                if (q.isNotBlank() &&
                    !subj.name.contains(q, ignoreCase = true) &&
                    !subj.nameEn.contains(q, ignoreCase = true)
                ) {
                    return@mapNotNull null
                }
                subj to matchCount
            }
        }
    }

    // Chapters belonging to selectedSubjects (or first matching subject when single source selected)
    val chapterChoices = remember(bank, cfg.selectedSubjects, cfg.examSource) {
        if (bank == null || cfg.selectedSubjects.isEmpty()) emptyList()
        else {
            buildList {
                cfg.selectedSubjects.sorted().forEach { si ->
                    val subj = bank.subjects.getOrNull(si) ?: return@forEach
                    val chapLists = bank.byChapter.getOrNull(si).orEmpty()
                    subj.chapters.forEachIndexed { gi, chap ->
                        val chQs = chapLists.getOrNull(gi).orEmpty()
                        val cnt = chQs.count { viewModel.matchesCustomExamSource(it, subj, cfg.examSource) }
                        if (cnt > 0) {
                            add(Triple(subj, chap, cnt))
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg),
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Live Matched Hero Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_quiz_hero"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isEn) "Custom Quiz Builder" else "🎛️ कस्टम क्विज़ बिल्डर",
                                    color = SafarColors.Accent,
                                    fontSize = (12.5f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = if (isEn) "$matchingCount questions matched" else "$matchingCount प्रश्न फ़िल्टर में उपलब्ध",
                                    color = SafarColors.Ink,
                                    fontSize = (20f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SafarColors.Pill,
                                border = BorderStroke(1.dp, SafarColors.Border),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { viewModel.resetCustomQuizCfg() }
                                    .testTag("custom_quiz_reset_btn"),
                            ) {
                                Text(
                                    text = if (isEn) "↺ Reset" else "↺ रीसेट",
                                    color = SafarColors.Muted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val scopeLbl = when {
                                cfg.selectedChapters.isNotEmpty() -> "${cfg.selectedChapters.size} अध्याय"
                                cfg.selectedSubjects.isNotEmpty() -> "${cfg.selectedSubjects.size} विषय"
                                else -> "सभी विषय"
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SafarColors.Pill,
                            ) {
                                Text(
                                    text = "📌 $scopeLbl",
                                    color = SafarColors.Ink,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SafarColors.Pill,
                            ) {
                                Text(
                                    text = "🎯 चयनित: $effectiveCount Qs · ~$etaLabel",
                                    color = SafarColors.Mint,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 1. Source / Exam Filter
            item {
                CustomSectionCard(title = if (isEn) "1. Source & Exam Bank" else "1. स्रोत व परीक्षा बैंक") {
                    val sources = listOf(
                        "all" to "सभी बैंक",
                        "core" to "📚 Core GK",
                        "comp" to "💻 कंप्यूटर",
                        "pyq" to "🚂 सभी PYQ",
                        "ntpc_gl" to "NTPC GL",
                        "ntpc_ug" to "NTPC UG",
                        "group_d" to "Group-D",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        sources.forEach { (key, label) ->
                            SafarToolPill(
                                label = label,
                                highlight = cfg.examSource == key,
                                tag = "custom_source_$key",
                                onClick = {
                                    viewModel.updateCustomQuizCfg(
                                        cfg.copy(
                                            examSource = key,
                                            selectedSubjects = emptySet(),
                                            selectedChapters = emptySet(),
                                        )
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // 2. Multi-Subject Selector
            item {
                CustomSectionCard(
                    title = if (isEn) "2. Select Subjects (Multi-select)" else "2. विषय चुनें (एक या अनेक)",
                    trailingActionLabel = if (cfg.selectedSubjects.isNotEmpty()) {
                        if (isEn) "Clear (${cfg.selectedSubjects.size})" else "साफ़ करें (${cfg.selectedSubjects.size})"
                    } else null,
                    onTrailingAction = {
                        viewModel.updateCustomQuizCfg(
                            cfg.copy(selectedSubjects = emptySet(), selectedChapters = emptySet())
                        )
                    },
                ) {
                    OutlinedTextField(
                        value = subjectSearch,
                        onValueChange = { subjectSearch = it },
                        placeholder = {
                            Text(
                                text = if (isEn) "Filter subjects..." else "विषय खोजें (जैसे विज्ञान, इतिहास, PYQ)...",
                                color = SafarColors.Muted,
                                fontSize = 13.sp,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SafarColors.Pill,
                            unfocusedContainerColor = SafarColors.Pill,
                            focusedBorderColor = SafarColors.Accent,
                            unfocusedBorderColor = SafarColors.Border,
                            focusedTextColor = SafarColors.Ink,
                            unfocusedTextColor = SafarColors.Ink,
                            cursorColor = SafarColors.Accent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_subj_search"),
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafarToolPill(
                            label = "सभी (${sourceSubjects.size})",
                            highlight = cfg.selectedSubjects.isEmpty(),
                            tag = "custom_subj_all",
                            onClick = {
                                viewModel.updateCustomQuizCfg(
                                    cfg.copy(selectedSubjects = emptySet(), selectedChapters = emptySet())
                                )
                            },
                        )
                        sourceSubjects.forEach { (subj, cnt) ->
                            val selected = subj.index in cfg.selectedSubjects
                            SafarToolPill(
                                label = "${subj.name} ($cnt)",
                                highlight = selected,
                                tag = "custom_subj_${subj.index}",
                                onClick = { viewModel.toggleCustomQuizSubject(subj.index) },
                            )
                        }
                    }
                }
            }

            // 3. Multi-Chapter Selector (shown whenever 1+ subjects selected)
            if (chapterChoices.isNotEmpty()) {
                item {
                    CustomSectionCard(
                        title = if (isEn) "3. Select Chapters (Optional)" else "3. अध्याय चुनें (${chapterChoices.size} उपलब्ध)",
                        trailingActionLabel = if (cfg.selectedChapters.isNotEmpty()) {
                            if (isEn) "All Chapters" else "सभी अध्याय"
                        } else null,
                        onTrailingAction = {
                            viewModel.updateCustomQuizCfg(cfg.copy(selectedChapters = emptySet()))
                        },
                    ) {
                        val visibleChapters = if (showAllChapters || chapterChoices.size <= 16) {
                            chapterChoices
                        } else {
                            chapterChoices.take(16)
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SafarToolPill(
                                label = "सभी अध्याय",
                                highlight = cfg.selectedChapters.isEmpty(),
                                tag = "custom_chap_all",
                                onClick = {
                                    viewModel.updateCustomQuizCfg(cfg.copy(selectedChapters = emptySet()))
                                },
                            )
                            visibleChapters.forEach { (subj, chap, cnt) ->
                                val key = "${subj.index}:${chap.index}"
                                val prefix = if (cfg.selectedSubjects.size > 1) "${subj.name.take(10)} · " else ""
                                SafarToolPill(
                                    label = "$prefix${chap.name} ($cnt)",
                                    highlight = key in cfg.selectedChapters,
                                    tag = "custom_chap_${subj.index}_${chap.index}",
                                    onClick = { viewModel.toggleCustomQuizChapter(subj.index, chap.index) },
                                )
                            }
                        }
                        if (chapterChoices.size > 16) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SafarColors.Pill,
                                border = BorderStroke(1.dp, SafarColors.Border),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showAllChapters = !showAllChapters }
                                    .testTag("custom_chap_toggle_more"),
                            ) {
                                Text(
                                    text = if (showAllChapters) {
                                        "▲ कम अध्याय दिखाएँ"
                                    } else {
                                        "▼ बाकी ${chapterChoices.size - 16} अध्याय भी दिखाएँ"
                                    },
                                    color = SafarColors.Accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 4. Difficulty & Status Filters
            item {
                CustomSectionCard(title = if (isEn) "4. Difficulty & Question Status" else "4. कठिनाई व स्थिति फ़िल्टर") {
                    Text(
                        text = if (isEn) "Difficulty (Multi-select)" else "कठिनाई स्तर (खाली = सभी)",
                        color = SafarColors.Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafarToolPill(
                            label = "सभी स्तर",
                            highlight = cfg.difficultyLevels.isEmpty(),
                            tag = "custom_diff_all",
                            onClick = { viewModel.updateCustomQuizCfg(cfg.copy(difficultyLevels = emptySet())) },
                        )
                        listOf(
                            "easy" to "🟢 Easy",
                            "mod" to "🟡 Moderate",
                            "hard" to "🔴 Hard",
                        ).forEach { (lvl, lbl) ->
                            SafarToolPill(
                                label = lbl,
                                highlight = lvl in cfg.difficultyLevels,
                                tag = "custom_diff_$lvl",
                                onClick = { viewModel.toggleCustomQuizDifficulty(lvl) },
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isEn) "Progress Status" else "अभ्यास स्थिति",
                        color = SafarColors.Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "all" to "📚 सभी",
                            "unattempted" to "✨ बिना प्रयास",
                            "weak" to "❌ कमज़ोर",
                            "bookmarked" to "⭐ बुकमार्क",
                            "unread" to "📖 अपठित",
                            "known" to "✅ पक्के",
                        ).forEach { (key, lbl) ->
                            SafarToolPill(
                                label = lbl,
                                highlight = cfg.statusFilter == key,
                                tag = "custom_status_$key",
                                onClick = { viewModel.updateCustomQuizCfg(cfg.copy(statusFilter = key)) },
                            )
                        }
                    }
                }
            }

            // 5. Question Count + Custom Number Input
            item {
                CustomSectionCard(title = if (isEn) "5. Question Count" else "5. प्रश्नों की संख्या") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(10, 20, 30, 50, 100, 0).forEach { n ->
                            val lbl = if (n == 0) "सभी ($matchingCount)" else "$n"
                            SafarToolPill(
                                label = lbl,
                                highlight = cfg.count == n,
                                tag = "custom_count_$n",
                                onClick = {
                                    customCountDraft = ""
                                    viewModel.updateCustomQuizCfg(cfg.copy(count = n))
                                },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customCountDraft,
                        onValueChange = { raw ->
                            val digits = raw.filter(Char::isDigit).take(4)
                            customCountDraft = digits
                            val parsed = digits.toIntOrNull()
                            if (parsed != null && parsed > 0) {
                                viewModel.updateCustomQuizCfg(cfg.copy(count = parsed))
                            }
                        },
                        placeholder = {
                            Text(
                                text = if (isEn) "Or type exact count (e.g. 15, 45, 75)" else "या अपनी संख्या लिखें (जैसे 15, 45, 75)",
                                color = SafarColors.Muted,
                                fontSize = 13.sp,
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SafarColors.Pill,
                            unfocusedContainerColor = SafarColors.Pill,
                            focusedBorderColor = SafarColors.Accent,
                            unfocusedBorderColor = SafarColors.Border,
                            focusedTextColor = SafarColors.Ink,
                            unfocusedTextColor = SafarColors.Ink,
                            cursorColor = SafarColors.Accent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_count_input"),
                    )
                }
            }

            // 6. Quiz Behavior & Exam Pattern
            item {
                CustomSectionCard(title = if (isEn) "6. Quiz Preferences" else "6. क्विज़ सेटिंग्स व पैटर्न") {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafarToolPill(
                            label = if (cfg.examStyle == "ntpc_2026") "🎯 NTPC 2026 Priority" else "📘 Standard Mix",
                            highlight = cfg.examStyle == "ntpc_2026",
                            tag = "custom_style_toggle",
                            onClick = {
                                val nextStyle = if (cfg.examStyle == "ntpc_2026") "standard" else "ntpc_2026"
                                viewModel.updateCustomQuizCfg(cfg.copy(examStyle = nextStyle))
                            },
                        )
                        SafarToolPill(
                            label = if (cfg.shuffle) "🔀 क्रम मिलाएँ ON" else "➡️ क्रमशः (Order)",
                            highlight = cfg.shuffle,
                            tag = "custom_shuffle_toggle",
                            onClick = { viewModel.updateCustomQuizCfg(cfg.copy(shuffle = !cfg.shuffle)) },
                        )
                        SafarToolPill(
                            label = if (cfg.autoAdvance) "⚡ ऑटो-अगला ON" else "⏸️ मैनुअल अगला",
                            highlight = cfg.autoAdvance,
                            tag = "custom_auto_toggle",
                            onClick = { viewModel.updateCustomQuizCfg(cfg.copy(autoAdvance = !cfg.autoAdvance)) },
                        )
                        SafarToolPill(
                            label = when (state.lang) {
                                "en" -> "🌐 EN"
                                "bi" -> "🌐 HI + EN"
                                else -> "🌐 हिंदी"
                            },
                            highlight = state.lang == "bi",
                            tag = "custom_lang_toggle",
                            onClick = viewModel::toggleLanguage,
                        )
                    }
                }
            }

            // Launch Button
            item {
                SafarWhitePillButton(
                    text = if (effectiveCount > 0) {
                        "▶ कस्टम क्विज़ शुरू करें ($effectiveCount Qs · ~$etaLabel)"
                    } else {
                        "इस फ़िल्टर में कोई प्रश्न नहीं मिला"
                    },
                    enabled = effectiveCount > 0,
                    onClick = viewModel::launchCustomFilteredQuiz,
                    tag = "custom_quiz_launch_btn",
                )
            }
        }
    }
}

@Composable
private fun CustomSectionCard(
    title: String,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    color = SafarColors.Ink,
                    fontSize = (14.5f * zoom).sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (trailingActionLabel != null && onTrailingAction != null) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onTrailingAction)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = trailingActionLabel,
                            color = SafarColors.Accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            content()
        }
    }
}
