package com.example.ui.safar

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.AiGeneratedMcq
import com.example.data.ssc.AiMindMapTree
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SafarMindMapScreen(
    worlds: List<SafarWorld>,
    initialWorldId: String?,
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    generatingChapKey: String?,
    aiMindMaps: Map<String, AiMindMapTree> = emptyMap(),
    generatingMindMapKey: String? = null,
    aiMindMapError: String? = null,
    onStartQuiz: (title: String, questions: List<SscQuestion>) -> Unit,
    onStartAiMcqsQuiz: (title: String, mcqs: List<AiGeneratedMcq>, si: Int, gi: Int, isComp: Boolean) -> Unit = { _, _, _, _, _ -> },
    onGenerateAiPack: (subjectIndex: Int, chapterIndex: Int) -> Unit,
    onGenerateAiMindMap: (key: String, subjectIndex: Int, chapterIndex: Int, worldTitle: String) -> Unit = { _, _, _, _ -> },
    onDismissMindMapError: () -> Unit = {},
    onSaveAiMcq: (srcId: String, si: Int, gi: Int, isComp: Boolean, mcq: AiGeneratedMcq) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var activeWorldId by remember(initialWorldId) {
        mutableStateOf(worlds.firstOrNull { it.id == initialWorldId }?.id)
    }
    val activeWorld = remember(worlds, activeWorldId) {
        activeWorldId?.let { id -> worlds.firstOrNull { it.id == id } }
    }

    // Default to Organic Vertical Tree — readable full-width Devanagari, zero clipping!
    var viewMode by remember { mutableStateOf(MindMapViewMode.TREE) }
    var searchOpen by remember { mutableStateOf(false) }
    var globalSearch by remember { mutableStateOf("") }
    var subjectSearch by remember(activeWorldId) { mutableStateOf("") }

    // Overview state
    var overviews by remember { mutableStateOf<List<SubjectOverviewSummary>>(emptyList()) }
    var isOverviewLoading by remember { mutableStateOf(true) }
    var overviewCategory by remember { mutableStateOf("all") } // all | gk | comp | weak
    var expandedOverviewId by remember { mutableStateOf<String?>(null) }
    var globalHits by remember { mutableStateOf<List<GlobalFactHit>>(emptyList()) }
    var isSearchingGlobal by remember { mutableStateOf(false) }

    // Subject deep mind-map state
    var mindMap by remember { mutableStateOf<SubjectMindMap?>(null) }
    var isBuilding by remember { mutableStateOf(false) }
    var filterMode by remember(activeWorldId) { mutableStateOf("all") } // all | big | extra | weak
    var expandedBranchKey by remember(activeWorldId) { mutableStateOf<String?>(null) }
    var selectedCanvasBranchId by remember(activeWorldId) { mutableStateOf<String?>(null) }
    var useAiTree by remember(activeWorldId) { mutableStateOf(false) }
    var activeAiTreeKey by remember(activeWorldId) { mutableStateOf<String?>(null) }
    var expandedAiBranchIdx by remember(activeWorldId) { mutableStateOf<Int?>(0) }

    LaunchedEffect(worlds, progress.attempts.size, progress.known.size, progress.memory.size) {
        isOverviewLoading = true
        overviews = withContext(Dispatchers.Default) {
            SafarMindMapEngine.buildAllOverviews(worlds, bank, progress)
        }
        if (expandedOverviewId == null) {
            expandedOverviewId = overviews.firstOrNull()?.worldId
        }
        isOverviewLoading = false
    }

    LaunchedEffect(globalSearch, activeWorldId, worlds) {
        if (activeWorldId != null) return@LaunchedEffect
        val q = globalSearch.trim()
        if (q.length < 2) {
            globalHits = emptyList()
            isSearchingGlobal = false
            return@LaunchedEffect
        }
        isSearchingGlobal = true
        delay(180)
        globalHits = withContext(Dispatchers.Default) {
            SafarMindMapEngine.searchAllSubjects(worlds, bank, progress, q, maxResults = 50)
        }
        isSearchingGlobal = false
    }

    LaunchedEffect(activeWorld?.id, progress.attempts.size, progress.known.size) {
        val w = activeWorld ?: run {
            mindMap = null
            isBuilding = false
            return@LaunchedEffect
        }
        isBuilding = true
        val built = withContext(Dispatchers.Default) {
            SafarMindMapEngine.buildSubjectMindMap(w, bank, progress)
        }
        mindMap = built
        if (expandedBranchKey == null || built.branches.none { it.key == expandedBranchKey }) {
            expandedBranchKey = built.branches.firstOrNull()?.key
        }
        isBuilding = false
    }

    val returnToOverview = activeWorld != null && initialWorldId == null
    BackHandler(enabled = searchOpen || returnToOverview) {
        when {
            searchOpen -> {
                searchOpen = false
                if (activeWorld == null) globalSearch = "" else subjectSearch = ""
            }
            returnToOverview -> activeWorldId = null
        }
    }

    val activeSearchText = if (activeWorld == null) globalSearch else subjectSearch

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.HomeGradient)
            .statusBarsPadding(),
    ) {
        // 1. Minimal calm top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = {
                    if (returnToOverview) activeWorldId = null else onBack()
                },
                modifier = Modifier.testTag("mindmap_back_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "वापस",
                    tint = SafarColors.Ink,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeWorld?.title?.let { safarCleanName(it) } ?: "Mind Map",
                    color = SafarColors.Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (activeWorld == null) "सभी विषय · ज्ञान का नक्शा" else "सभी विषय › ${safarCleanName(activeWorld.title)}",
                    color = SafarColors.Muted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) {
                        if (activeWorld == null) globalSearch = "" else subjectSearch = ""
                    }
                },
                modifier = Modifier.testTag("mindmap_search_toggle"),
            ) {
                Icon(
                    imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (searchOpen) "खोज बंद करें" else "खोजें",
                    tint = if (searchOpen) SafarColors.Gold else SafarColors.Ink,
                )
            }
        }

        // Expandable search bar
        AnimatedVisibility(
            visible = searchOpen,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            OutlinedTextField(
                value = activeSearchText,
                onValueChange = { if (activeWorld == null) globalSearch = it else subjectSearch = it },
                placeholder = {
                    Text(
                        text = if (activeWorld == null) "किसी भी विषय में खोजें (उदा. अनुच्छेद 32, विटामिन)…"
                        else "${safarCleanName(activeWorld.title)} के फ़ैक्ट्स में खोजें…",
                        color = SafarColors.Muted,
                        fontSize = 13.sp,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SafarColors.Card,
                    unfocusedContainerColor = SafarColors.Card,
                    focusedBorderColor = SafarColors.Gold,
                    unfocusedBorderColor = SafarColors.Border,
                    focusedTextColor = SafarColors.Ink,
                    unfocusedTextColor = SafarColors.Ink,
                    cursorColor = SafarColors.Gold,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("mindmap_search_input"),
            )
        }

        // 2. Single clean segmented mode switch (Tree | Canvas | Cards)
        MindMapSegmentedSwitch(
            selected = viewMode,
            onSelect = { viewMode = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        )

        // 3. Compact color-dot subject switcher strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SubjectDotChip(
                label = "सभी (${worlds.size})",
                dotColor = SafarColors.Gold,
                selected = activeWorld == null,
                onClick = { activeWorldId = null },
                tag = "mindmap_all_pill",
            )
            worlds.forEach { w ->
                val c = SafarColors.WorldColors[w.colorIndex % SafarColors.WorldColors.size]
                SubjectDotChip(
                    label = safarCleanName(w.title),
                    dotColor = c,
                    selected = w.id == activeWorld?.id,
                    onClick = { activeWorldId = w.id },
                    tag = "mindmap_subj_${w.id}",
                )
            }
        }

        // 4. Main Content Area
        if (activeWorld == null) {
            AllSubjectsMindMapView(
                worlds = worlds,
                overviews = overviews,
                isLoading = isOverviewLoading,
                viewMode = viewMode,
                category = overviewCategory,
                onCategoryChange = { overviewCategory = it },
                expandedId = expandedOverviewId,
                onToggleExpand = { id -> expandedOverviewId = if (expandedOverviewId == id) null else id },
                selectedCanvasId = selectedCanvasBranchId,
                onSelectCanvasId = { selectedCanvasBranchId = it },
                searchQuery = globalSearch,
                searchHits = globalHits,
                isSearching = isSearchingGlobal,
                onOpenSubject = { wid -> activeWorldId = wid },
                onOpenHit = { hit ->
                    val q = bank.byId[hit.node.sourceId]
                    if (q != null) onStartQuiz("${safarCleanName(hit.worldTitle)} · ${hit.chapterTitle}", listOf(q))
                },
                onStartExtraQuiz = {
                    scope.launch {
                        val extraMix = withContext(Dispatchers.Default) {
                            val fw = when (overviewCategory) {
                                "gk" -> worlds.filter { bank.subjects.getOrNull(it.subjectIndex)?.isComp != true }
                                "comp" -> worlds.filter { bank.subjects.getOrNull(it.subjectIndex)?.isComp == true }
                                else -> worlds
                            }
                            SafarMindMapEngine.buildAllExtraSampleQuiz(fw, limit = 25)
                        }
                        if (extraMix.isNotEmpty()) onStartQuiz("Extra Facts Quiz", extraMix)
                    }
                },
                onStartWeakQuiz = {
                    val weakQs = bank.allQuestions.filter { q ->
                        val catOk = when (overviewCategory) {
                            "gk" -> !q.isComp
                            "comp" -> q.isComp
                            else -> true
                        }
                        if (!catOk) return@filter false
                        val m = progress.memory[q.id]
                        m != null && m.wrong > 0 && m.box < 3
                    }
                    if (weakQs.isNotEmpty()) onStartQuiz("Weak Qs (${weakQs.size})", weakQs.shuffled())
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else if (isBuilding || mindMap == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = SafarColors.Gold)
                    Text("${safarCleanName(activeWorld.title)} का माइंड मैप तैयार हो रहा है…", color = SafarColors.Muted, fontSize = 14.sp)
                }
            }
        } else {
            val map = mindMap!!
            val subjAiKey = "subj_${map.subjectIndex}"
            val displayedAiKey = activeAiTreeKey?.takeIf { aiMindMaps.containsKey(it) } ?: subjAiKey
            val activeAiTree = aiMindMaps[displayedAiKey]
            val isSubjAiGen = generatingMindMapKey == subjAiKey
            val isCompSubject = bank.subjects.getOrNull(map.subjectIndex)?.isComp == true
            val accent = SafarColors.WorldColors[activeWorld.colorIndex % SafarColors.WorldColors.size]

            val qLower = subjectSearch.trim().lowercase()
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
                                fn.facts.any { it.lowercase().contains(qLower) } ||
                                fn.kvPairs.any { it.first.lowercase().contains(qLower) || it.second.lowercase().contains(qLower) }
                        }
                }
            }

            val swipeThresholdPx = remember(density) { with(density) { 84.dp.toPx() } }
            val activeIdx = remember(worlds, activeWorld.id) { worlds.indexOfFirst { it.id == activeWorld.id } }
            var dragTotal by remember(activeWorld.id) { mutableFloatStateOf(0f) }

            val swipeModifier = if (viewMode != MindMapViewMode.CANVAS && qLower.isEmpty()) {
                Modifier.pointerInput(activeWorld.id, worlds.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragTotal = 0f },
                        onDragCancel = { dragTotal = 0f },
                        onDragEnd = {
                            val total = dragTotal
                            dragTotal = 0f
                            if (total < -swipeThresholdPx && activeIdx >= 0 && activeIdx + 1 < worlds.size) {
                                activeWorldId = worlds[activeIdx + 1].id
                            } else if (total > swipeThresholdPx && activeIdx > 0) {
                                activeWorldId = worlds[activeIdx - 1].id
                            } else if (total > swipeThresholdPx && activeIdx == 0) {
                                activeWorldId = null
                            }
                        },
                        onHorizontalDrag = { _, d -> dragTotal += d },
                    )
                }
            } else Modifier

            SubjectMindMapView(
                map = map,
                accent = accent,
                viewMode = viewMode,
                filterMode = filterMode,
                onFilterChange = { filterMode = it },
                shownBranches = shownBranches,
                bank = bank,
                progress = progress,
                expandedBranchKey = expandedBranchKey,
                onToggleBranch = { k -> expandedBranchKey = if (expandedBranchKey == k) null else k },
                selectedCanvasBranchId = selectedCanvasBranchId,
                onSelectCanvasBranch = { selectedCanvasBranchId = it },
                aiMindMaps = aiMindMaps,
                activeAiTree = activeAiTree,
                useAiTree = useAiTree,
                onUseAiTreeChange = { useAiTree = it },
                expandedAiBranchIdx = expandedAiBranchIdx,
                onToggleAiBranch = { i -> expandedAiBranchIdx = if (expandedAiBranchIdx == i) null else i },
                isSubjAiGen = isSubjAiGen,
                generatingMindMapKey = generatingMindMapKey,
                generatingChapKey = generatingChapKey,
                aiMindMapError = aiMindMapError,
                isCompSubject = isCompSubject,
                onGenerateSubjAiTree = {
                    activeAiTreeKey = subjAiKey
                    useAiTree = true
                    onGenerateAiMindMap(subjAiKey, map.subjectIndex, -1, map.title)
                },
                onOpenOrGenerateChapAiTree = { chIdx ->
                    val k = "chap_${map.subjectIndex}_$chIdx"
                    activeAiTreeKey = k
                    useAiTree = true
                    if (!aiMindMaps.containsKey(k)) {
                        onGenerateAiMindMap(k, map.subjectIndex, chIdx, map.title)
                    } else {
                        expandedAiBranchIdx = 0
                    }
                },
                onGenerateAiPack = onGenerateAiPack,
                onDismissMindMapError = onDismissMindMapError,
                onStartQuiz = onStartQuiz,
                onStartAiMcqsQuiz = onStartAiMcqsQuiz,
                modifier = Modifier.weight(1f).fillMaxWidth().then(swipeModifier),
            )
        }
    }
}

@Composable
private fun SubjectDotChip(
    label: String,
    dotColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) dotColor.copy(alpha = 0.24f) else SafarColors.Card,
        border = BorderStroke(if (selected) 1.4.dp else 1.dp, if (selected) dotColor else SafarColors.Border),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
            Text(
                text = label,
                color = if (selected) SafarColors.Ink else SafarColors.Muted,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AllSubjectsMindMapView(
    worlds: List<SafarWorld>,
    overviews: List<SubjectOverviewSummary>,
    isLoading: Boolean,
    viewMode: MindMapViewMode,
    category: String,
    onCategoryChange: (String) -> Unit,
    expandedId: String?,
    onToggleExpand: (String) -> Unit,
    selectedCanvasId: String?,
    onSelectCanvasId: (String?) -> Unit,
    searchQuery: String,
    searchHits: List<GlobalFactHit>,
    isSearching: Boolean,
    onOpenSubject: (String) -> Unit,
    onOpenHit: (GlobalFactHit) -> Unit,
    onStartExtraQuiz: () -> Unit,
    onStartWeakQuiz: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filtered = remember(overviews, category) {
        overviews.filter { o ->
            when (category) {
                "gk" -> !o.isComp
                "comp" -> o.isComp
                "weak" -> o.weakCount > 0
                else -> true
            }
        }
    }
    val totalFacts = remember(filtered) { filtered.sumOf { it.totalFacts } }
    val totalCh = remember(filtered) { filtered.sumOf { it.chapterCount } }
    val totalMastered = remember(filtered) { filtered.sumOf { it.masteredCount } }
    val totalQs = remember(filtered) { filtered.sumOf { it.totalQuestions } }
    val overallPct = if (totalQs > 0) ((totalMastered * 100f) / totalQs).toInt().coerceIn(0, 100) else 0
    val totalWeak = remember(filtered) { filtered.sumOf { it.weakCount } }

    if (isLoading && overviews.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = SafarColors.Gold)
        }
        return
    }

    // Live search results view
    if (searchQuery.trim().length >= 2) {
        LazyColumn(
            modifier = modifier.widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text = if (isSearching) "खोज रहे हैं…" else "${searchHits.size} परिणाम मिले",
                    color = SafarColors.Muted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            itemsIndexed(searchHits, key = { i, h -> "${h.node.sourceId}_$i" }) { _, hit ->
                val c = SafarColors.WorldColors[hit.colorIndex % SafarColors.WorldColors.size]
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, c.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenHit(hit) },
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${safarCleanName(hit.worldTitle)} · ${hit.chapterTitle}",
                            color = c,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(text = hit.node.prompt, color = SafarColors.Ink, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text(text = "उत्तर: ${hit.node.answer}", color = SafarColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        hit.node.facts.firstOrNull()?.let { f ->
                            Text(text = f, color = SafarColors.Muted, fontSize = 12.5.sp, lineHeight = 18.sp)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
        return
    }

    // Canvas mode (Zoomable XMind-style Radial Tree)
    if (viewMode == MindMapViewMode.CANVAS) {
        val treeSpecs = remember(filtered) {
            filtered.mapIndexed { idx, ov ->
                val c = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]
                TreeBranchSpec(
                    id = ov.worldId,
                    title = safarCleanName(ov.title),
                    meta = "${ov.chapterCount} अध्याय · ${ov.totalFacts} फ़ैक्ट्स",
                    badge = "${ov.masteredPct}%",
                    color = c,
                    leaves = ov.previewChapters.mapIndexed { ci, ch ->
                        val kv = ov.previewKvChips.getOrNull(ci)
                        TreeLeafSpec(
                            id = "${ov.worldId}_ch_$ci",
                            label = ch,
                            subLabel = kv?.let { "${it.first} → ${it.second}" }.orEmpty(),
                            color = c,
                        )
                    },
                    progressPct = ov.masteredPct,
                )
            }
        }
        Column(modifier = modifier) {
            CategoryFilterRow(overviews, category, onCategoryChange)
            InteractiveMindMapTree(
                rootTitle = "मेरा सफ़र",
                rootSubtitle = "${filtered.size} विषय · $totalCh अध्याय",
                rootColor = SafarColors.Gold,
                branches = treeSpecs,
                selectedBranchId = selectedCanvasId,
                onSelectBranch = onSelectCanvasId,
                onOpenBranch = onOpenSubject,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
        return
    }

    // Organic Vertical Tree (Default) OR 2-column Cards grid
    LazyColumn(
        modifier = modifier
            .widthIn(max = 680.dp)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(if (viewMode == MindMapViewMode.CARDS) 12.dp else 0.dp),
    ) {
        item {
            MindMapRootHero(
                eyebrow = "ज्ञान का नक्शा · ${filtered.size} विषय",
                title = "सभी विषय एक जगह",
                subtitle = "$totalCh अध्याय · $totalFacts त्वरित फ़ैक्ट्स",
                accent = SafarColors.Gold,
                masteryPct = overallPct,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MindMapActionChip(
                        label = "Extra Facts Quiz",
                        icon = Icons.Rounded.Bolt,
                        containerColor = SafarColors.Gold,
                        contentColor = SafarColors.GoldInk,
                        borderColor = SafarColors.Gold,
                        onClick = onStartExtraQuiz,
                    )
                    if (totalWeak > 0) {
                        MindMapActionChip(
                            label = "कमज़ोर सवाल ($totalWeak)",
                            icon = Icons.Rounded.TrackChanges,
                            containerColor = SafarColors.Pink.copy(alpha = 0.22f),
                            contentColor = SafarColors.Pink,
                            borderColor = SafarColors.Pink.copy(alpha = 0.55f),
                            onClick = onStartWeakQuiz,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            CategoryFilterRow(overviews, category, onCategoryChange, padded = false)
            Spacer(Modifier.height(10.dp))
        }

        if (filtered.isEmpty()) {
            item {
                MindMapNoticeBanner(
                    text = "इस फ़िल्टर में अभी कोई विषय नहीं है। 'सभी' चुनकर सब देखें।",
                    accent = SafarColors.Cyan,
                )
            }
        } else if (viewMode == MindMapViewMode.CARDS) {
            val rows = filtered.chunked(2)
            itemsIndexed(rows, key = { i, _ -> "mm_row_$i" }) { rowIdx, pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEachIndexed { colIdx, ov ->
                        val c = SafarColors.WorldColors[(rowIdx * 2 + colIdx) % SafarColors.WorldColors.size]
                        MindMapSubjectGridCard(
                            ov = ov.copy(title = safarCleanName(ov.title)),
                            accent = c,
                            onClick = { onOpenSubject(ov.worldId) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            itemsIndexed(filtered, key = { _, ov -> ov.worldId }) { idx, ov ->
                val c = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]
                MindMapVerticalBranchNode(
                    title = safarCleanName(ov.title),
                    meta = "${ov.chapterCount} अध्याय · ${ov.totalFacts} फ़ैक्ट्स",
                    badge = "${ov.masteredPct}%",
                    accent = c,
                    isExpanded = expandedId == ov.worldId,
                    isLast = idx == filtered.lastIndex,
                    weakCount = ov.weakCount,
                    onToggle = { onToggleExpand(ov.worldId) },
                ) {
                    if (ov.previewKvChips.isNotEmpty()) {
                        ov.previewKvChips.take(3).forEach { (k, v) ->
                            MindMapKvConnectionRow(keyText = k, valueText = v, accent = c)
                        }
                    } else if (ov.previewChapters.isNotEmpty()) {
                        ov.previewChapters.take(3).forEachIndexed { ci, ch ->
                            MindMapFactBullet(index = ci + 1, text = ch, accent = c)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        MindMapActionChip(
                            label = "पूरा माइंड मैप खोलें",
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            containerColor = c,
                            contentColor = SafarColors.Ink,
                            borderColor = c,
                            onClick = { onOpenSubject(ov.worldId) },
                            tag = "mindmap_open_${ov.worldId}",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    overviews: List<SubjectOverviewSummary>,
    category: String,
    onCategoryChange: (String) -> Unit,
    padded: Boolean = true,
) {
    val gkCount = remember(overviews) { overviews.count { !it.isComp } }
    val compCount = remember(overviews) { overviews.count { it.isComp } }
    val weakCount = remember(overviews) { overviews.count { it.weakCount > 0 } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .then(if (padded) Modifier.padding(horizontal = 16.dp, vertical = 4.dp) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SafarToolPill("सभी (${overviews.size})", highlight = category == "all", onClick = { onCategoryChange("all") })
        SafarToolPill("GK ($gkCount)", highlight = category == "gk", onClick = { onCategoryChange("gk") })
        SafarToolPill("Computer ($compCount)", highlight = category == "comp", onClick = { onCategoryChange("comp") })
        if (weakCount > 0) {
            SafarToolPill("कमज़ोर ($weakCount)", highlight = category == "weak", onClick = { onCategoryChange("weak") })
        }
    }
}

@Composable
private fun SubjectMindMapView(
    map: SubjectMindMap,
    accent: Color,
    viewMode: MindMapViewMode,
    filterMode: String,
    onFilterChange: (String) -> Unit,
    shownBranches: List<MindMapBranch>,
    bank: SscQuestionBank,
    progress: SscProgressSnapshot,
    expandedBranchKey: String?,
    onToggleBranch: (String) -> Unit,
    selectedCanvasBranchId: String?,
    onSelectCanvasBranch: (String?) -> Unit,
    aiMindMaps: Map<String, AiMindMapTree>,
    activeAiTree: AiMindMapTree?,
    useAiTree: Boolean,
    onUseAiTreeChange: (Boolean) -> Unit,
    expandedAiBranchIdx: Int?,
    onToggleAiBranch: (Int) -> Unit,
    isSubjAiGen: Boolean,
    generatingMindMapKey: String?,
    generatingChapKey: String?,
    aiMindMapError: String?,
    isCompSubject: Boolean,
    onGenerateSubjAiTree: () -> Unit,
    onOpenOrGenerateChapAiTree: (Int) -> Unit,
    onGenerateAiPack: (Int, Int) -> Unit,
    onDismissMindMapError: () -> Unit,
    onStartQuiz: (String, List<SscQuestion>) -> Unit,
    onStartAiMcqsQuiz: (String, List<AiGeneratedMcq>, Int, Int, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allExtraQs = remember(map) { map.branches.flatMap { it.extraQuestions } }
    val allWeakQs = remember(map, bank) {
        map.branches.flatMap { br -> br.factNodes.filter { it.isWeak }.mapNotNull { bank.byId[it.sourceId] } }
    }

    // Canvas mode (Bank OR AI Tree)
    if (viewMode == MindMapViewMode.CANVAS) {
        Column(modifier = modifier) {
            SubjectAiStrip(
                activeAiTree = activeAiTree,
                useAiTree = useAiTree,
                isSubjAiGen = isSubjAiGen,
                onUseAiTreeChange = onUseAiTreeChange,
                onGenerateSubjAiTree = onGenerateSubjAiTree,
                onPlayAiQuiz = {
                    activeAiTree?.let { onStartAiMcqsQuiz("AI ${it.title}", it.mcqs, map.subjectIndex, 0, isCompSubject) }
                },
            )
            if (!aiMindMapError.isNullOrBlank()) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    MindMapNoticeBanner(aiMindMapError, SafarColors.Pink, isWarning = true, onClick = onDismissMindMapError)
                }
            }
            if (useAiTree && activeAiTree != null) {
                val aiSpecs = remember(activeAiTree) {
                    activeAiTree.branches.mapIndexed { bi, ab ->
                        val c = SafarColors.WorldColors[bi % SafarColors.WorldColors.size]
                        TreeBranchSpec(
                            id = "${activeAiTree.key}_$bi",
                            title = ab.title,
                            meta = ab.summary,
                            badge = "${ab.subNodes.size}",
                            color = c,
                            leaves = ab.subNodes.mapIndexed { si, sn ->
                                TreeLeafSpec("${activeAiTree.key}_${bi}_$si", sn.term, sn.detail, c)
                            },
                            progressPct = 100,
                        )
                    }
                }
                InteractiveMindMapTree(
                    rootTitle = activeAiTree.title,
                    rootSubtitle = activeAiTree.centralSummary.ifBlank { "${activeAiTree.branches.size} AI शाखाएँ" },
                    rootColor = SafarColors.Purple,
                    branches = aiSpecs,
                    selectedBranchId = selectedCanvasBranchId,
                    onSelectBranch = onSelectCanvasBranch,
                    onOpenBranch = { onSelectCanvasBranch(it) },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else {
                val bankSpecs = remember(shownBranches) {
                    shownBranches.mapIndexed { idx, br ->
                        val c = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]
                        val leaves = if (br.topKvChips.isNotEmpty()) {
                            br.topKvChips.take(10).mapIndexed { li, (k, v) -> TreeLeafSpec("${br.key}_kv_$li", k, v, c) }
                        } else {
                            br.factNodes.take(8).mapIndexed { li, fn -> TreeLeafSpec("${br.key}_f_$li", fn.answer, fn.prompt, c) }
                        }
                        TreeBranchSpec(
                            id = br.key,
                            title = br.title,
                            meta = "${br.questionCount}Q · ${br.totalFacts} फ़ैक्ट्स",
                            badge = "${br.masteryPct}%",
                            color = c,
                            leaves = leaves,
                            progressPct = br.masteryPct,
                        )
                    }
                }
                InteractiveMindMapTree(
                    rootTitle = safarCleanName(map.title),
                    rootSubtitle = "${map.branches.size} अध्याय · ${map.totalFacts} फ़ैक्ट्स",
                    rootColor = accent,
                    branches = bankSpecs,
                    selectedBranchId = selectedCanvasBranchId,
                    onSelectBranch = onSelectCanvasBranch,
                    onOpenBranch = { bKey ->
                        val br = shownBranches.firstOrNull { it.key == bKey } ?: return@InteractiveMindMapTree
                        val qs = br.factNodes.mapNotNull { bank.byId[it.sourceId] }
                        if (qs.isNotEmpty()) onStartQuiz("${br.title} (${qs.size}Q)", qs.shuffled())
                    },
                    actionBar = { spec ->
                        val br = shownBranches.firstOrNull { it.key == spec.id } ?: return@InteractiveMindMapTree
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MindMapActionChip(
                                label = "क्विज़ (${br.questionCount})",
                                icon = Icons.Rounded.PlayArrow,
                                containerColor = SafarColors.Gold,
                                contentColor = SafarColors.GoldInk,
                                borderColor = SafarColors.Gold,
                                onClick = {
                                    val qs = br.factNodes.mapNotNull { bank.byId[it.sourceId] }
                                    if (qs.isNotEmpty()) onStartQuiz("${br.title} (${qs.size}Q)", qs.shuffled())
                                },
                            )
                            if (br.extraQuestions.isNotEmpty()) {
                                MindMapActionChip(
                                    label = "Extra (${br.extraQuestions.size})",
                                    icon = Icons.Rounded.Bolt,
                                    onClick = { onStartQuiz("Extra · ${br.title}", br.extraQuestions.shuffled()) },
                                )
                            }
                            MindMapActionChip(
                                label = "AI ट्री",
                                icon = Icons.Rounded.Psychology,
                                onClick = { onOpenOrGenerateChapAiTree(br.chapterIndex) },
                            )
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
        return
    }

    // Organic Vertical Tree (Default) OR Scannable Cards view
    LazyColumn(
        modifier = modifier
            .widthIn(max = 680.dp)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(if (viewMode == MindMapViewMode.CARDS) 12.dp else 0.dp),
    ) {
        item {
            MindMapRootHero(
                eyebrow = if (useAiTree && activeAiTree != null) "AI माइंड मैप" else "अध्याय माइंड मैप",
                title = if (useAiTree && activeAiTree != null) activeAiTree.title else safarCleanName(map.title),
                subtitle = if (useAiTree && activeAiTree != null) {
                    activeAiTree.centralSummary.ifBlank { "${activeAiTree.branches.size} AI शाखाएँ" }
                } else {
                    "${map.branches.size} अध्याय · ${map.totalFacts} फ़ैक्ट्स · ${map.totalExtraQs} Extra Qs"
                },
                accent = if (useAiTree && activeAiTree != null) SafarColors.Purple else accent,
                masteryPct = map.masteredPct,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MindMapActionChip(
                        label = when {
                            isSubjAiGen -> "AI ट्री बन रहा…"
                            activeAiTree != null && !useAiTree -> "AI ट्री देखें"
                            activeAiTree != null && useAiTree -> "↻ AI ट्री फिर बनाएँ"
                            else -> "AI ट्री बनाएँ"
                        },
                        icon = Icons.Rounded.Psychology,
                        containerColor = SafarColors.Purple,
                        contentColor = SafarColors.Ink,
                        borderColor = SafarColors.Purple,
                        enabled = !isSubjAiGen,
                        onClick = {
                            if (activeAiTree != null && !useAiTree) onUseAiTreeChange(true)
                            else onGenerateSubjAiTree()
                        },
                    )
                    if (allExtraQs.isNotEmpty()) {
                        MindMapActionChip(
                            label = "Extra (${allExtraQs.size})",
                            icon = Icons.Rounded.Bolt,
                            containerColor = SafarColors.Gold,
                            contentColor = SafarColors.GoldInk,
                            borderColor = SafarColors.Gold,
                            onClick = { onStartQuiz("${safarCleanName(map.title)} Extra", allExtraQs.shuffled()) },
                        )
                    }
                    if (allWeakQs.isNotEmpty()) {
                        MindMapActionChip(
                            label = "कमज़ोर (${allWeakQs.size})",
                            icon = Icons.Rounded.TrackChanges,
                            containerColor = SafarColors.Pink.copy(alpha = 0.22f),
                            contentColor = SafarColors.Pink,
                            borderColor = SafarColors.Pink.copy(alpha = 0.55f),
                            onClick = { onStartQuiz("${safarCleanName(map.title)} Weak", allWeakQs.shuffled()) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            if (activeAiTree != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SafarToolPill("अध्याय ट्री", highlight = !useAiTree, onClick = { onUseAiTreeChange(false) })
                    SafarToolPill("AI ट्री", highlight = useAiTree, onClick = { onUseAiTreeChange(true) })
                    if (useAiTree && activeAiTree.mcqs.isNotEmpty()) {
                        SafarToolPill(
                            "▶ AI Quiz (${activeAiTree.mcqs.size})",
                            highlight = true,
                            onClick = { onStartAiMcqsQuiz("AI ${activeAiTree.title}", activeAiTree.mcqs, map.subjectIndex, 0, isCompSubject) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (isSubjAiGen || generatingMindMapKey != null) {
                MindMapNoticeBanner("AI इस विषय का माइंड मैप, ट्रिक्स और एग्ज़ाम ट्रैप तैयार कर रहा है…", SafarColors.Purple)
                Spacer(Modifier.height(8.dp))
            }
            if (!aiMindMapError.isNullOrBlank()) {
                MindMapNoticeBanner("$aiMindMapError (हटाने के लिए टैप करें)", SafarColors.Pink, isWarning = true, onClick = onDismissMindMapError)
                Spacer(Modifier.height(8.dp))
            }

            if (!useAiTree) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SafarToolPill("सभी (${map.branches.size})", highlight = filterMode == "all", onClick = { onFilterChange("all") })
                    SafarToolPill("बड़े सवाल", highlight = filterMode == "big", onClick = { onFilterChange("big") })
                    SafarToolPill("Extra Qs", highlight = filterMode == "extra", onClick = { onFilterChange("extra") })
                    SafarToolPill("कमज़ोर", highlight = filterMode == "weak", onClick = { onFilterChange("weak") })
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        // AI Tree content (Organic Bezier vertical branches + Trick & Trap callouts)
        if (useAiTree && activeAiTree != null) {
            itemsIndexed(activeAiTree.branches, key = { i, _ -> "ai_br_${activeAiTree.key}_$i" }) { bi, ab ->
                val c = SafarColors.WorldColors[bi % SafarColors.WorldColors.size]
                MindMapVerticalBranchNode(
                    title = ab.title,
                    meta = ab.summary,
                    badge = "${ab.subNodes.size} बिंदु",
                    accent = c,
                    isExpanded = expandedAiBranchIdx == bi,
                    isLast = bi == activeAiTree.branches.lastIndex,
                    onToggle = { onToggleAiBranch(bi) },
                ) {
                    ab.subNodes.forEach { sn ->
                        MindMapKvConnectionRow(keyText = sn.term, valueText = sn.detail, accent = c)
                    }
                    if (ab.memoryHook.isNotBlank()) {
                        MindMapCallout(
                            label = "याद रखने की ट्रिक",
                            text = ab.memoryHook,
                            accent = SafarColors.Mint,
                            icon = Icons.Rounded.TipsAndUpdates,
                        )
                    }
                    if (ab.examTrap.isNotBlank()) {
                        MindMapCallout(
                            label = "एग्ज़ाम ट्रैप (सावधान)",
                            text = ab.examTrap,
                            accent = SafarColors.Pink,
                            icon = Icons.Rounded.WarningAmber,
                        )
                    }
                }
            }
        } else if (viewMode == MindMapViewMode.CARDS) {
            // Flat scannable Quick-Revision Fact Cards for rapid pre-exam cramming
            itemsIndexed(shownBranches, key = { _, br -> "card_${br.key}" }) { idx, br ->
                val c = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, c.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(br.title, color = SafarColors.Ink, fontSize = 15.5.sp, fontWeight = FontWeight.Black)
                                Text("${br.questionCount} सवाल · ${br.totalFacts} फ़ैक्ट्स", color = SafarColors.Muted, fontSize = 12.sp)
                            }
                            MindMapMasteryRing(br.masteryPct, c, size = 42.dp, strokeWidth = 4.dp)
                        }
                        br.topKvChips.take(5).forEach { (k, v) ->
                            MindMapKvConnectionRow(k, v, c)
                        }
                        if (br.topKvChips.isEmpty()) {
                            br.factNodes.take(3).forEachIndexed { fi, fn ->
                                MindMapFactBullet(fi + 1, "${fn.answer} — ${fn.prompt}", c, fn.isWeak)
                            }
                        }
                        MindMapBranchActionStrip(
                            questionCount = br.questionCount,
                            extraCount = br.extraQuestions.size,
                            hasAiTree = aiMindMaps.containsKey("chap_${map.subjectIndex}_${br.chapterIndex}"),
                            isAiTreeGenerating = generatingMindMapKey == "chap_${map.subjectIndex}_${br.chapterIndex}",
                            isAiPackGenerating = generatingChapKey == "${map.subjectIndex}_${br.chapterIndex}",
                            aiMcqCount = progress.aiChapterPacks["${map.subjectIndex}_${br.chapterIndex}"]?.mcqs?.size ?: 0,
                            onQuiz = {
                                val qs = br.factNodes.mapNotNull { bank.byId[it.sourceId] }
                                if (qs.isNotEmpty()) onStartQuiz("${br.title} (${qs.size}Q)", qs.shuffled())
                            },
                            onExtraQuiz = { onStartQuiz("Extra · ${br.title}", br.extraQuestions.shuffled()) },
                            onAiTree = { onOpenOrGenerateChapAiTree(br.chapterIndex) },
                            onAiFacts = { onGenerateAiPack(map.subjectIndex, br.chapterIndex) },
                            onPlayAiMcqs = {
                                val mcqs = progress.aiChapterPacks["${map.subjectIndex}_${br.chapterIndex}"]?.mcqs.orEmpty()
                                if (mcqs.isNotEmpty()) onStartAiMcqsQuiz("AI · ${br.title}", mcqs, map.subjectIndex, br.chapterIndex, isCompSubject)
                            },
                        )
                    }
                }
            }
        } else {
            // DEFAULT: Organic Vertical Bezier Mind-Map Tree
            itemsIndexed(shownBranches, key = { _, br -> br.key }) { idx, br ->
                val c = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]
                val aiPackKey = "${map.subjectIndex}_${br.chapterIndex}"
                val chapAiKey = "chap_${map.subjectIndex}_${br.chapterIndex}"
                val aiPack = progress.aiChapterPacks[aiPackKey]

                MindMapVerticalBranchNode(
                    title = br.title,
                    meta = "${br.questionCount} सवाल · ${br.totalFacts} फ़ैक्ट्स",
                    badge = "${br.masteryPct}%",
                    accent = c,
                    isExpanded = expandedBranchKey == br.key,
                    isLast = idx == shownBranches.lastIndex,
                    weakCount = br.weakCount,
                    onToggle = { onToggleBranch(br.key) },
                ) {
                    if (br.topKvChips.isNotEmpty()) {
                        Text("मुख्य संबंध (Key → Value)", color = c, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                        br.topKvChips.take(6).forEach { (k, v) ->
                            MindMapKvConnectionRow(k, v, c)
                        }
                    }

                    val displayFacts = remember(br, filterMode) {
                        br.factNodes
                            .filter {
                                when (filterMode) {
                                    "big" -> it.isBig
                                    "weak" -> it.isWeak
                                    else -> true
                                }
                            }
                            .take(6)
                    }
                    if (displayFacts.isNotEmpty()) {
                        Text("त्वरित रिवीज़न बिंदु", color = SafarColors.Muted, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        displayFacts.forEachIndexed { fi, fn ->
                            val line = fn.facts.firstOrNull()?.takeIf { it.isNotBlank() } ?: "${fn.prompt} → ${fn.answer}"
                            MindMapFactBullet(index = fi + 1, text = line, accent = c, isWeak = fn.isWeak)
                        }
                    }

                    aiPack?.takeIf { it.facts.isNotEmpty() }?.let { pack ->
                        Text("AI के ज़रूरी बिंदु", color = SafarColors.Purple, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                        pack.facts.take(4).forEachIndexed { mi, fact ->
                            MindMapFactBullet(index = mi + 1, text = fact, accent = SafarColors.Purple)
                        }
                    }

                    MindMapBranchActionStrip(
                        questionCount = br.questionCount,
                        extraCount = br.extraQuestions.size,
                        hasAiTree = aiMindMaps.containsKey(chapAiKey),
                        isAiTreeGenerating = generatingMindMapKey == chapAiKey,
                        isAiPackGenerating = generatingChapKey == aiPackKey,
                        aiMcqCount = aiPack?.mcqs?.size ?: 0,
                        onQuiz = {
                            val qs = br.factNodes.mapNotNull { bank.byId[it.sourceId] }
                            if (qs.isNotEmpty()) onStartQuiz("${br.title} (${qs.size}Q)", qs.shuffled())
                        },
                        onExtraQuiz = { onStartQuiz("Extra · ${br.title}", br.extraQuestions.shuffled()) },
                        onAiTree = { onOpenOrGenerateChapAiTree(br.chapterIndex) },
                        onAiFacts = { onGenerateAiPack(map.subjectIndex, br.chapterIndex) },
                        onPlayAiMcqs = {
                            val mcqs = aiPack?.mcqs.orEmpty()
                            if (mcqs.isNotEmpty()) onStartAiMcqsQuiz("AI · ${br.title}", mcqs, map.subjectIndex, br.chapterIndex, isCompSubject)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SubjectAiStrip(
    activeAiTree: AiMindMapTree?,
    useAiTree: Boolean,
    isSubjAiGen: Boolean,
    onUseAiTreeChange: (Boolean) -> Unit,
    onGenerateSubjAiTree: () -> Unit,
    onPlayAiQuiz: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (activeAiTree != null) {
            SafarToolPill("AI ट्री", highlight = useAiTree, onClick = { onUseAiTreeChange(true) })
            SafarToolPill("अध्याय ट्री", highlight = !useAiTree, onClick = { onUseAiTreeChange(false) })
            if (activeAiTree.mcqs.isNotEmpty()) {
                SafarToolPill("▶ AI Quiz (${activeAiTree.mcqs.size})", highlight = true, onClick = onPlayAiQuiz)
            }
        }
        SafarToolPill(
            label = when {
                isSubjAiGen -> "AI ट्री बन रहा…"
                activeAiTree != null -> "↻ नया AI ट्री"
                else -> "AI ट्री बनाएँ"
            },
            highlight = activeAiTree == null,
            onClick = { if (!isSubjAiGen) onGenerateSubjAiTree() },
        )
    }
}
