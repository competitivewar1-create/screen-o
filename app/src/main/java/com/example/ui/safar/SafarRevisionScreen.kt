package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.AiExplainCard
import com.example.data.ssc.SscEnglishEntry
import com.example.data.ssc.SscQuestion

private enum class RevisionTab(val labelHi: String, val tag: String) {
    MISTAKES("Mistakes", "rev_tab_mistakes"),
    SAVED("Saved", "rev_tab_saved"),
    DUE("Due Today", "rev_tab_due"),
}

private val REV_WRONG_REASONS = listOf(
    "concept" to "Concept Gap",
    "silly" to "Silly Error",
    "guess" to "Guess",
    "time" to "Time",
)

/**
 * Unified clean Revision screen:
 *   - Mistakes (with reason filter + inline tagger + weakest-reason CTA)
 *   - Saved (bookmarked)
 *   - Due Today (SRS due)
 * Bilingual question cards with inline search, AI mnemonic tricks, audio listen/stop, Practice and Flashcards.
 */
@Composable
fun SafarRevisionScreen(
    mistakeQuestions: List<SscQuestion>,
    savedQuestions: List<SscQuestion>,
    dueQuestions: List<SscQuestion>,
    englishLookup: (String) -> SscEnglishEntry?,
    bookmarkedIds: Set<String>,
    lang: String,
    initialTab: Int = 0,
    quizCount: Int = 25,
    wrongReasons: Map<String, String> = emptyMap(),
    aiExplainCache: Map<String, Map<String, AiExplainCard>> = emptyMap(),
    aiExplainLoadingIds: Set<String> = emptySet(),
    onSetWrongReason: (String, String) -> Unit = { _, _ -> },
    onExplainOne: ((SscQuestion) -> Unit)? = null,
    onUpdateQuizCount: (Int) -> Unit = {},
    onPracticeList: (title: String, questions: List<SscQuestion>) -> Unit,
    onOpenFlashcards: () -> Unit,
    onToggleBookmark: (String) -> Unit,
) {
    val zoom = LocalSafarZoom.current
    val speech = rememberSafarSpeechController()
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var searchQuery by remember { mutableStateOf("") }
    var reasonFilter by remember { mutableStateOf("all") }
    var visibleCount by remember(activeTab, searchQuery, reasonFilter) { mutableIntStateOf(20) }

    val baseList = when (activeTab) {
        0 -> mistakeQuestions
        1 -> savedQuestions
        else -> dueQuestions
    }

    val activeList = remember(baseList, activeTab, searchQuery, reasonFilter, wrongReasons, lang) {
        val qNorm = searchQuery.trim().lowercase()
        baseList.filter { item ->
            if (activeTab == 0 && reasonFilter != "all" && wrongReasons[item.id] != reasonFilter) {
                return@filter false
            }
            if (qNorm.isNotEmpty()) {
                val en = englishLookup(item.id)
                val hay = listOfNotNull(
                    item.prompt,
                    item.correctAnswer,
                    item.sectionLabel,
                    en?.prompt,
                    en?.answer,
                ).joinToString(" ").lowercase()
                if (!hay.contains(qNorm)) return@filter false
            }
            true
        }
    }

    val weakestReason = remember(mistakeQuestions, wrongReasons) {
        val counts = mutableMapOf<String, Int>()
        mistakeQuestions.forEach { q ->
            val r = wrongReasons[q.id]
            if (!r.isNullOrBlank()) counts[r] = (counts[r] ?: 0) + 1
        }
        val top = counts.maxByOrNull { it.value } ?: return@remember null
        val qs = mistakeQuestions.filter { wrongReasons[it.id] == top.key }
        if (qs.isEmpty()) null else Triple(top.key, REV_WRONG_REASONS.firstOrNull { it.first == top.key }?.second ?: top.key, qs)
    }

    val activeTitle = when (activeTab) {
        0 -> if (reasonFilter == "all") "Review Mistakes" else "Fix · ${REV_WRONG_REASONS.firstOrNull { it.first == reasonFilter }?.second ?: reasonFilter}"
        1 -> "Saved Questions"
        else -> "Due Today"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Revision",
                    color = SafarColors.Ink,
                    fontSize = (22f * zoom).sp,
                    fontWeight = FontWeight.Black,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (speech.isSpeaking) {
                        SafarToolPill(
                            label = "⏹ Stop Audio",
                            highlight = true,
                            onClick = { speech.stop() },
                            tag = "rev_stop_audio_btn",
                        )
                    }
                    SafarToolPill(
                        label = "Flashcards",
                        onClick = onOpenFlashcards,
                        tag = "rev_flashcards_btn",
                    )
                }
            }

            // 3 Clear Tabs: Mistakes | Saved | Due Today
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SafarColors.Card,
                border = BorderStroke(1.dp, SafarColors.Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val counts = listOf(mistakeQuestions.size, savedQuestions.size, dueQuestions.size)
                    RevisionTab.entries.forEachIndexed { idx, tab ->
                        val selected = activeTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) SafarColors.Accent else SafarColors.Card)
                                .clickable { activeTab = idx }
                                .padding(horizontal = 6.dp, vertical = 10.dp)
                                .testTag(tab.tag),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${tab.labelHi} (${counts[idx]})",
                                color = if (selected) SafarColors.AccentInk else SafarColors.Ink,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text("Search revision queue…", color = SafarColors.Muted, fontSize = 13.5.sp)
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = "Search revision", tint = SafarColors.Muted)
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = SafarColors.Muted,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { searchQuery = "" },
                        )
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SafarColors.Card,
                    unfocusedContainerColor = SafarColors.Card,
                    focusedBorderColor = SafarColors.Accent,
                    unfocusedBorderColor = SafarColors.Border,
                    focusedTextColor = SafarColors.Ink,
                    unfocusedTextColor = SafarColors.Ink,
                    cursorColor = SafarColors.Accent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rev_search_input"),
            )

            if (activeTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SafarToolPill(
                        label = "All",
                        highlight = reasonFilter == "all",
                        onClick = { reasonFilter = "all" },
                        tag = "rev_reason_all",
                    )
                    REV_WRONG_REASONS.forEach { (key, lbl) ->
                        SafarToolPill(
                            label = lbl,
                            highlight = reasonFilter == key,
                            onClick = { reasonFilter = key },
                            tag = "rev_reason_$key",
                        )
                    }
                }

                if (weakestReason != null) {
                    SafarToolPill(
                        label = "⚡ Fix Top Mistake: ${weakestReason.second} (${weakestReason.third.size} Qs) →",
                        highlight = true,
                        onClick = {
                            onPracticeList("Fix · ${weakestReason.second}", weakestReason.third)
                        },
                        tag = "rev_weakest_cta",
                    )
                }
            }

            if (activeList.isNotEmpty()) {
                val targetCnt = formatQuizCountLabel(activeList.size, quizCount)
                SafarQuizCountBar(
                    selectedCount = quizCount,
                    onSelectCount = onUpdateQuizCount,
                    label = "Practice Questions",
                    tagPrefix = "rev_qcnt",
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SafarColors.Accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPracticeList(activeTitle, activeList) }
                        .testTag("rev_practice_btn"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Practice $targetCnt of ${activeList.size} Qs →",
                            color = SafarColors.AccentInk,
                            fontSize = (15f * zoom).sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (activeList.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Style,
                                contentDescription = null,
                                tint = SafarColors.Accent,
                                modifier = Modifier.size(34.dp),
                            )
                            Text(
                                text = when {
                                    searchQuery.isNotBlank() || (activeTab == 0 && reasonFilter != "all") ->
                                        "No questions match the current filter"
                                    activeTab == 0 -> "अभी कोई गलती नहीं है!"
                                    activeTab == 1 -> "अभी कोई सवाल Save नहीं है"
                                    else -> "आज के सभी Due सवाल पूरे हो गए"
                                },
                                color = SafarColors.Ink,
                                fontSize = (17f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = when {
                                    searchQuery.isNotBlank() || (activeTab == 0 && reasonFilter != "all") ->
                                        "Try clearing search or switching reason filter."
                                    activeTab == 0 -> "गलत होने वाले सवाल अपने आप यहाँ जुड़ जाएँगे।"
                                    activeTab == 1 -> "किसी भी सवाल में ☆ दबाकर यहाँ सेव करें।"
                                    else -> "नया अभ्यास करने के लिए 'सीखें' खोलें।"
                                },
                                color = SafarColors.Muted,
                                fontSize = (13.5f * zoom).sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                val slice = activeList.take(visibleCount)
                itemsIndexed(slice, key = { idx, q -> "rev_${activeTab}_${idx}_${q.id}" }) { idx, q ->
                    val en = englishLookup(q.id)
                    val isSaved = q.id in bookmarkedIds
                    val pText = if (lang == "en" && !en?.prompt.isNullOrBlank()) en!!.prompt else q.prompt
                    val secP = if (lang == "bi" && !en?.prompt.isNullOrBlank() && en!!.prompt != pText) en.prompt else null
                    val aText = if (lang == "en" && !en?.answer.isNullOrBlank()) en!!.answer else q.correctAnswer
                    val secA = if (lang == "bi" && !en?.answer.isNullOrBlank() && en!!.answer != aText) en.answer else null
                    val expRaw = q.explanation.ifBlank { q.detail }
                    val eText = if (lang == "en" && !en?.explanation.isNullOrBlank()) en!!.explanation else expRaw
                    val cachedExp = aiExplainCache[q.id]?.get("simple") ?: aiExplainCache[q.id]?.get("deep")
                    val isExpLoading = "${q.id}:simple" in aiExplainLoadingIds || "${q.id}:deep" in aiExplainLoadingIds
                    val curReason = wrongReasons[q.id].orEmpty()
                    val speechId = "rev_${q.id}"
                    val speakingHere = speech.isSpeaking && speech.activeId == speechId
                    val speechBody = listOf(pText, "Answer: $aText", eText.take(240)).filter { it.isNotBlank() }.joinToString(". ")

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SafarColors.Card,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier.fillMaxWidth(),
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
                                Text(
                                    text = safarCleanName(q.sectionLabel),
                                    color = SafarColors.Accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SafarToolPill(
                                        label = if (speakingHere) "⏹ Stop" else "🔊 Listen",
                                        highlight = speakingHere,
                                        onClick = { speech.speak(speechId, speechBody) },
                                        tag = "rev_audio_${q.id}",
                                    )
                                    if (cachedExp == null && onExplainOne != null) {
                                        SafarToolPill(
                                            label = if (isExpLoading) "✨…" else "✨ Trick",
                                            highlight = false,
                                            onClick = { if (!isExpLoading) onExplainOne(q) },
                                            tag = "rev_trick_${q.id}",
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onToggleBookmark(q.id) }
                                            .padding(6.dp)
                                            .testTag("rev_bookmark_${q.id}"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = if (isSaved) "Remove bookmark" else "Save question",
                                            tint = if (isSaved) SafarColors.Accent else SafarColors.Muted,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${idx + 1}. $pText",
                                color = SafarColors.Ink,
                                fontSize = (17f * zoom).sp,
                                lineHeight = (24f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (!secP.isNullOrBlank()) {
                                Text(
                                    text = secP,
                                    color = SafarColors.Muted,
                                    fontSize = (13.5f * zoom).sp,
                                    lineHeight = (19f * zoom).sp,
                                )
                            }
                            Text(
                                text = "सही उत्तर: $aText" + (if (!secA.isNullOrBlank()) " · $secA" else ""),
                                color = SafarColors.Mint,
                                fontSize = (15f * zoom).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (eText.isNotBlank()) {
                                Text(
                                    text = eText,
                                    color = SafarColors.Muted,
                                    fontSize = (14f * zoom).sp,
                                    lineHeight = (20.5f * zoom).sp,
                                )
                            }
                            if (cachedExp != null && (cachedExp.memoryTrick.isNotBlank() || cachedExp.examTrap.isNotBlank())) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SafarColors.SelBg,
                                    border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (cachedExp.memoryTrick.isNotBlank()) {
                                            Text(
                                                text = "🧠 Memory Trick: ${cachedExp.memoryTrick}",
                                                color = SafarColors.Ink,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        if (cachedExp.examTrap.isNotBlank()) {
                                            Text(
                                                text = "⚠️ Exam Trap: ${cachedExp.examTrap}",
                                                color = SafarColors.Muted,
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                }
                            }
                            if (activeTab == 0) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    REV_WRONG_REASONS.forEach { (key, lbl) ->
                                        SafarToolPill(
                                            label = lbl,
                                            highlight = curReason == key,
                                            onClick = { onSetWrongReason(q.id, key) },
                                            tag = "rev_tag_${q.id}_$key",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (visibleCount < activeList.size) {
                    item {
                        SafarColorPillButton(
                            text = "और देखें (${activeList.size - visibleCount} बाकी)",
                            bgColor = SafarColors.Card,
                            onClick = { visibleCount += 20 },
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
