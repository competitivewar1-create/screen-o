package com.example.ui.safar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.AiChapterPack
import com.example.data.ssc.AiGeneratedMcq
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SafarMindMapScreen(
    worlds: List<SafarWorld>,
    initialWorldId: String?,
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    generatingChapKey: String?,
    onStartQuiz: (title: String, questions: List<SscQuestion>) -> Unit,
    onGenerateAiPack: (subjectIndex: Int, chapterIndex: Int) -> Unit,
    onSaveAiMcq: (srcId: String, si: Int, gi: Int, isComp: Boolean, mcq: AiGeneratedMcq) -> Unit,
    onBack: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    var activeWorldId by remember(worlds, initialWorldId) {
        mutableStateOf(
            worlds.firstOrNull { it.id == initialWorldId }?.id
                ?: worlds.firstOrNull { it.title.contains("जीव") || it.title.contains("विज्ञान") }?.id
                ?: worlds.firstOrNull()?.id
        )
    }
    val activeWorld = remember(worlds, activeWorldId) {
        worlds.firstOrNull { it.id == activeWorldId } ?: worlds.firstOrNull()
    }

    var mindMap by remember { mutableStateOf<SubjectMindMap?>(null) }
    var isBuilding by remember { mutableStateOf(true) }
    var filterMode by remember { mutableStateOf("all") } // all | big | extra | weak
    var searchQuery by remember { mutableStateOf("") }
    var expandedKey by remember(activeWorldId) { mutableStateOf<String?>(null) }

    LaunchedEffect(activeWorld?.id, progress.attempts.size, progress.known.size) {
        val w = activeWorld ?: return@LaunchedEffect
        isBuilding = true
        val built = withContext(Dispatchers.Default) {
            SafarMindMapEngine.buildSubjectMindMap(w, bank, progress)
        }
        mindMap = built
        if (expandedKey == null) expandedKey = built.branches.firstOrNull()?.key
        isBuilding = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.HomeGradient)
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(
            title = "🧠 Mind Map",
            onBack = onBack,
        )

        // Subject World Selector Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SafarColors.Bg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            worlds.forEach { w ->
                SafarToolPill(
                    label = w.title,
                    highlight = w.id == activeWorld?.id,
                    onClick = { activeWorldId = w.id },
                    tag = "mindmap_subj_${w.id}",
                )
            }
        }

        if (isBuilding || mindMap == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(color = SafarColors.Gold)
                    Text(
                        text = "${activeWorld?.title ?: "विषय"} के फ़ैक्ट्स और माइंड मैप बन रहे हैं…",
                        color = SafarColors.Muted,
                        fontSize = 14.sp,
                    )
                }
            }
            return@Column
        }

        val map = mindMap!!
        val qLower = searchQuery.trim().lowercase()
        val shownBranches = remember(map, filterMode, qLower) {
            map.branches.filter { br ->
                val modeOk = when (filterMode) {
                    "big" -> br.bigCount > 0
                    "extra" -> br.extraQuestions.isNotEmpty()
                    "weak" -> br.weakCount > 0
                    else -> true
                }
                if (!modeOk) return@filter false
                if (qLower.isEmpty()) true
                else br.title.lowercase().contains(qLower) ||
                    br.factNodes.any { fn ->
                        fn.prompt.lowercase().contains(qLower) ||
                            fn.answer.lowercase().contains(qLower) ||
                            fn.facts.any { it.lowercase().contains(qLower) }
                    }
            }
        }

        val allExtraQs = remember(map) { map.branches.flatMap { it.extraQuestions } }
        val allWeakQs = remember(map, bank) {
            map.branches.flatMap { br ->
                br.factNodes.filter { it.isWeak }.mapNotNull { bank.byId[it.sourceId] }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ROOT SUBJECT MIND MAP CARD
            item {
                val rootAccent = SafarColors.WorldColors[(activeWorld?.colorIndex ?: 0) % SafarColors.WorldColors.size]
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = rootAccent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "ROOT · ${map.title}",
                            color = SafarColors.Ink.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                        )
                        Text(
                            text = "${map.branches.size} अध्याय · ${map.totalFacts} त्वरित फ़ैक्ट्स",
                            color = SafarColors.Ink,
                            fontSize = (22f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "बड़े/स्प्लिट सवाल: ${map.totalBig} · बने Extra Qs: ${map.totalExtraQs} · पक्के: ${map.masteredPct}%",
                            color = SafarColors.Ink.copy(alpha = 0.92f),
                            fontSize = (13.5f * zoom).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SafarColors.Ink,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(enabled = allExtraQs.isNotEmpty()) {
                                        onStartQuiz("${map.title} · Extra Qs", allExtraQs.shuffled().take(25))
                                    }
                                    .testTag("mindmap_all_extra_quiz"),
                            ) {
                                Text(
                                    text = "⚡ Extra Qs (${allExtraQs.size})",
                                    color = SafarColors.Bg,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SafarColors.Gold,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(enabled = allWeakQs.isNotEmpty()) {
                                        onStartQuiz("${map.title} · Weak", allWeakQs.shuffled().take(25))
                                    }
                                    .testTag("mindmap_all_weak_quiz"),
                            ) {
                                Text(
                                    text = "🎯 Weak (${allWeakQs.size})",
                                    color = SafarColors.GoldInk,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }

            // SEARCH + FILTER CHIPS
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("माइंड मैप फ़ैक्ट्स में खोजें…", color = SafarColors.Muted) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SafarColors.Card,
                            unfocusedContainerColor = SafarColors.Card,
                            focusedBorderColor = SafarColors.Gold,
                            unfocusedBorderColor = SafarColors.Border,
                            focusedTextColor = SafarColors.Ink,
                            unfocusedTextColor = SafarColors.Ink,
                            cursorColor = SafarColors.Gold,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafarToolPill("सभी (${map.branches.size})", highlight = filterMode == "all", onClick = { filterMode = "all" })
                        SafarToolPill("बड़े/Split सवाल", highlight = filterMode == "big", onClick = { filterMode = "big" })
                        SafarToolPill("Extra Qs", highlight = filterMode == "extra", onClick = { filterMode = "extra" })
                        SafarToolPill("Weak", highlight = filterMode == "weak", onClick = { filterMode = "weak" })
                    }
                }
            }

            // VISUAL TREE BRANCHES WITH CURVED CONNECTORS
            itemsIndexed(
                items = shownBranches,
                key = { _, br -> br.key },
            ) { idx, br ->
                val branchColor = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]
                val isExpanded = expandedKey == br.key
                val aiPackKey = "${map.subjectIndex}_${br.chapterIndex}"
                val aiPack = progress.aiChapterPacks[aiPackKey]
                val isAiGenerating = generatingChapKey == aiPackKey

                MindMapBranchCard(
                    branch = br,
                    branchColor = branchColor,
                    isExpanded = isExpanded,
                    isLast = idx == shownBranches.lastIndex,
                    filterMode = filterMode,
                    searchQuery = qLower,
                    aiPack = aiPack,
                    isAiGenerating = isAiGenerating,
                    onToggleExpand = {
                        expandedKey = if (isExpanded) null else br.key
                    },
                    onQuizChapter = {
                        val qs = br.factNodes.mapNotNull { bank.byId[it.sourceId] }
                        if (qs.isNotEmpty()) onStartQuiz(br.title, qs.shuffled().take(25))
                    },
                    onQuizExtra = {
                        if (br.extraQuestions.isNotEmpty()) {
                            onStartQuiz("⚡ ${br.title} Extra Qs", br.extraQuestions.shuffled())
                        }
                    },
                    onGenerateAi = { onGenerateAiPack(map.subjectIndex, br.chapterIndex) },
                    onSaveAiMcq = { mcq ->
                        val isComp = bank.subjects.getOrNull(map.subjectIndex)?.isComp == true
                        onSaveAiMcq("mm_${map.subjectIndex}_${br.chapterIndex}", map.subjectIndex, br.chapterIndex, isComp, mcq)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MindMapBranchCard(
    branch: MindMapBranch,
    branchColor: Color,
    isExpanded: Boolean,
    isLast: Boolean,
    filterMode: String,
    searchQuery: String,
    aiPack: AiChapterPack?,
    isAiGenerating: Boolean,
    onToggleExpand: () -> Unit,
    onQuizChapter: () -> Unit,
    onQuizExtra: () -> Unit,
    onGenerateAi: () -> Unit,
    onSaveAiMcq: (AiGeneratedMcq) -> Unit,
) {
    val zoom = LocalSafarZoom.current
    Row(modifier = Modifier.fillMaxWidth()) {
        // Vertical glowing mind-map trunk + curved elbow connector
        Canvas(
            modifier = Modifier
                .width(26.dp)
                .height(82.dp),
        ) {
            val spineX = size.width * 0.35f
            val midY = size.height * 0.50f
            drawLine(
                color = SafarColors.Ink.copy(alpha = 0.25f),
                start = Offset(spineX, 0f),
                end = Offset(spineX, if (isLast) midY else size.height),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val curve = Path().apply {
                moveTo(spineX, midY - 10.dp.toPx())
                quadraticTo(spineX, midY, size.width, midY)
            }
            drawPath(
                path = curve,
                color = branchColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )
            drawCircle(color = branchColor, radius = 6.dp.toPx(), center = Offset(spineX, midY))
        }

        Column(modifier = Modifier.weight(1f)) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SafarColors.Card,
                border = BorderStroke(if (isExpanded) 2.dp else 1.dp, if (isExpanded) branchColor else SafarColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onToggleExpand)
                    .testTag("mindmap_branch_${branch.chapterIndex}"),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(branchColor),
                                )
                                Text(
                                    text = branch.title,
                                    color = SafarColors.Ink,
                                    fontSize = (16.5f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${branch.questionCount} सवाल · ${branch.totalFacts} फ़ैक्ट्स · ${branch.extraQuestions.size} Extra Qs · ${branch.masteryPct}% पक्के",
                                color = SafarColors.Muted,
                                fontSize = (12.sp),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = if (isExpanded) "▾" else "▸",
                            color = branchColor,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }

                    // Key = Value Quick Revision Chips preview
                    if (branch.topKvChips.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            branch.topKvChips.take(if (isExpanded) 10 else 4).forEach { (k, v) ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = SafarColors.Pill,
                                    border = BorderStroke(1.dp, branchColor.copy(alpha = 0.55f)),
                                ) {
                                    Text(
                                        text = "$k = $v",
                                        color = SafarColors.Gold,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Branch action pills
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SafarToolPill("▶ Chapter Quiz", highlight = true, onClick = onQuizChapter)
                                if (branch.extraQuestions.isNotEmpty()) {
                                    SafarToolPill("⚡ Extra Qs (${branch.extraQuestions.size})", onClick = onQuizExtra)
                                }
                                SafarToolPill(
                                    label = if (isAiGenerating) "⏳ AI बना रहा…" else "✨ AI Extra Facts & Qs",
                                    onClick = { if (!isAiGenerating) onGenerateAi() },
                                    tag = "mindmap_ai_${branch.chapterIndex}",
                                )
                            }

                            // AI Generated Pack (cached & cloud-synced in p1_ai_chap)
                            aiPack?.let { pack ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = SafarColors.Pill,
                                    border = BorderStroke(1.dp, SafarColors.Mint.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "✨ AI स्प्लिट फ़ैक्ट्स व Extra Qs",
                                            color = SafarColors.Mint,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black,
                                        )
                                        pack.facts.forEach { f ->
                                            Text("• $f", color = SafarColors.Ink, fontSize = (13f * zoom).sp)
                                        }
                                        pack.mcqs.forEach { mcq ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = "Q: ${mcq.prompt} → ${mcq.options.firstOrNull().orEmpty()}",
                                                    color = SafarColors.Gold,
                                                    fontSize = 12.5.sp,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                SafarToolPill(label = "+ Save", onClick = { onSaveAiMcq(mcq) })
                                            }
                                        }
                                    }
                                }
                            }

                            // Split Fact Leaf Nodes (Big questions expanded into crisp bullets)
                            val shownNodes = branch.factNodes.filter { fn ->
                                val fOk = when (filterMode) {
                                    "big" -> fn.isBig
                                    "weak" -> fn.isWeak
                                    else -> true
                                }
                                if (!fOk) return@filter false
                                if (searchQuery.isEmpty()) true
                                else fn.prompt.lowercase().contains(searchQuery) ||
                                    fn.answer.lowercase().contains(searchQuery) ||
                                    fn.facts.any { it.lowercase().contains(searchQuery) }
                            }.take(40)

                            shownNodes.forEach { node ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SafarColors.Bg.copy(alpha = 0.65f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (node.isWeak) SafarColors.Pink.copy(alpha = 0.6f) else SafarColors.Border,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(
                                            text = "${if (node.isBig) "🧩 " else "• "}${node.prompt}",
                                            color = SafarColors.Ink,
                                            fontSize = (13.5f * zoom).sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "✓ ${node.answer}",
                                            color = SafarColors.Mint,
                                            fontSize = (13f * zoom).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        node.facts.forEach { f ->
                                            Text(
                                                text = "  ↳ $f",
                                                color = SafarColors.Muted,
                                                fontSize = (12.5f * zoom).sp,
                                                lineHeight = (18f * zoom).sp,
                                            )
                                        }
                                    }
                                }
                            }
                            if (branch.factNodes.size > 40) {
                                Text(
                                    text = "+ ${branch.factNodes.size - 40} और सवाल (ऊपर खोजें या Chapter Quiz खेलें)",
                                    color = SafarColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
