package com.example.ui.safar

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.AiChapterPack
import com.example.data.ssc.AiGeneratedMcq
import com.example.data.ssc.AiMindMapTree
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscQuestionBank
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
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
    val zoom = LocalSafarZoom.current
    val scope = rememberCoroutineScope()

    // null = All Subjects Complete Mind Map Overview
    var activeWorldId by remember(initialWorldId) {
        mutableStateOf(worlds.firstOrNull { it.id == initialWorldId }?.id)
    }
    val activeWorld = remember(worlds, activeWorldId) {
        activeWorldId?.let { id -> worlds.firstOrNull { it.id == id } }
    }

    // Overview state
    var overviews by remember { mutableStateOf<List<SubjectOverviewSummary>>(emptyList()) }
    var isOverviewLoading by remember { mutableStateOf(true) }
    var overviewCategory by remember { mutableStateOf("all") } // all | gk | comp | weak
    var globalSearch by remember { mutableStateOf("") }
    var globalHits by remember { mutableStateOf<List<GlobalFactHit>>(emptyList()) }
    var isSearchingGlobal by remember { mutableStateOf(false) }

    // Mind map view mode: true = Interactive Branching Tree, false = Detailed List
    var treeMode by remember { mutableStateOf(true) }
    var useAiTree by remember(activeWorldId) { mutableStateOf(false) }
    var selectedTreeOverviewId by remember { mutableStateOf<String?>(null) }
    var selectedTreeBranchKey by remember(activeWorldId) { mutableStateOf<String?>(null) }
    var selectedAiBranchId by remember(activeWorldId) { mutableStateOf<String?>(null) }
    var activeAiTreeKey by remember(activeWorldId) { mutableStateOf<String?>(null) }

    // Subject deep mind-map state
    var mindMap by remember { mutableStateOf<SubjectMindMap?>(null) }
    var isBuilding by remember { mutableStateOf(false) }
    var filterMode by remember { mutableStateOf("all") } // all | big | extra | weak
    var searchQuery by remember { mutableStateOf("") }
    var expandedKey by remember(activeWorldId) { mutableStateOf<String?>(null) }

    // Build all-subjects overviews once per bank/progress change
    LaunchedEffect(worlds, progress.attempts.size, progress.known.size, progress.memory.size) {
        isOverviewLoading = true
        val built = withContext(Dispatchers.Default) {
            SafarMindMapEngine.buildAllOverviews(worlds, bank, progress)
        }
        overviews = built
        isOverviewLoading = false
    }

    // Debounced global search across ALL 22 worlds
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
        val res = withContext(Dispatchers.Default) {
            SafarMindMapEngine.searchAllSubjects(worlds, bank, progress, q, maxResults = 50)
        }
        globalHits = res
        isSearchingGlobal = false
    }

    // Build deep chapter mind map when a specific subject is selected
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
        if (expandedKey == null || built.branches.none { it.key == expandedKey }) {
            expandedKey = built.branches.firstOrNull()?.key
        }
        isBuilding = false
    }

    // Pressing Back inside a subject (when opened from Overview) returns to All Subjects Overview first
    val returnToOverviewOnBack = activeWorld != null && initialWorldId == null
    BackHandler(enabled = returnToOverviewOnBack) {
        activeWorldId = null
        searchQuery = ""
        filterMode = "all"
    }

    val headerTitle = activeWorld?.let { "🧠 ${it.title}" } ?: "🧠 All Subjects Mind Map"
    val handleHeaderBack: () -> Unit = {
        if (returnToOverviewOnBack) {
            activeWorldId = null
            searchQuery = ""
            filterMode = "all"
        } else {
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.HomeGradient)
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(
            title = headerTitle,
            onBack = handleHeaderBack,
            trailing = {
                SafarToolPill(
                    label = if (treeMode) "📋 List" else "🌳 Tree",
                    highlight = treeMode,
                    onClick = { treeMode = !treeMode },
                    tag = "mindmap_mode_toggle",
                )
            },
        )

        // Persistent Subject Switcher Strip (All Subjects + ALL 22 worlds including Computer!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SafarColors.Bg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SafarToolPill(
                label = "🌐 सभी (${worlds.size})",
                highlight = activeWorld == null,
                onClick = {
                    activeWorldId = null
                    searchQuery = ""
                    filterMode = "all"
                },
                tag = "mindmap_all_subjects_pill",
            )
            worlds.forEach { w ->
                SafarToolPill(
                    label = w.title,
                    highlight = w.id == activeWorld?.id,
                    onClick = {
                        activeWorldId = w.id
                        searchQuery = ""
                        filterMode = "all"
                    },
                    tag = "mindmap_subj_${w.id}",
                )
            }
        }

        if (activeWorld == null) {
            if (treeMode && globalSearch.trim().length < 2 && overviews.isNotEmpty()) {
                val filteredOv = remember(overviews, overviewCategory) {
                    overviews.filter { o ->
                        when (overviewCategory) {
                            "gk" -> !o.isComp
                            "comp" -> o.isComp
                            "weak" -> o.weakCount > 0
                            else -> true
                        }
                    }
                }
                val gkCount = remember(overviews) { overviews.count { !it.isComp } }
                val compCount = remember(overviews) { overviews.count { it.isComp } }
                val totalFacts = remember(filteredOv) { filteredOv.sumOf { it.totalFacts } }
                val totalCh = remember(filteredOv) { filteredOv.sumOf { it.chapterCount } }
                val treeSpecs = remember(filteredOv) {
                    filteredOv.mapIndexed { idx, ov ->
                        val c = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]
                        TreeBranchSpec(
                            id = ov.worldId,
                            title = ov.title,
                            meta = "${ov.chapterCount} अध्याय · ${ov.totalFacts} फ़ैक्ट्स",
                            badge = if (ov.isComp) "COMP" else "${ov.masteredPct}%",
                            color = c,
                            leaves = ov.previewChapters.mapIndexed { ci, ch ->
                                val kv = ov.previewKvChips.getOrNull(ci)
                                TreeLeafSpec(
                                    id = "${ov.worldId}_ch_$ci",
                                    label = ch,
                                    subLabel = kv?.let { "${it.first} = ${it.second}" }.orEmpty(),
                                    color = c,
                                )
                            },
                            progressPct = ov.masteredPct,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafarToolPill("सभी (${overviews.size})", highlight = overviewCategory == "all", onClick = { overviewCategory = "all" })
                        SafarToolPill("GK ($gkCount)", highlight = overviewCategory == "gk", onClick = { overviewCategory = "gk" })
                        SafarToolPill("Computer ($compCount)", highlight = overviewCategory == "comp", onClick = { overviewCategory = "comp" })
                        SafarToolPill("🔍 Search", onClick = { treeMode = false })
                    }
                    InteractiveMindMapTree(
                        rootTitle = "🌳 सभी विषय (${filteredOv.size})",
                        rootSubtitle = "$totalCh अध्याय · $totalFacts फ़ैक्ट्स",
                        rootColor = SafarColors.Gold,
                        branches = treeSpecs,
                        selectedBranchId = selectedTreeOverviewId,
                        onSelectBranch = { selectedTreeOverviewId = it },
                        onOpenBranch = { wid ->
                            activeWorldId = wid
                            searchQuery = ""
                            filterMode = "all"
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
                return@Column
            }
            AllSubjectsOverviewContent(
                worlds = worlds,
                overviews = overviews,
                isLoading = isOverviewLoading,
                category = overviewCategory,
                onCategoryChange = { overviewCategory = it },
                searchQuery = globalSearch,
                onSearchChange = { globalSearch = it },
                searchHits = globalHits,
                isSearching = isSearchingGlobal,
                zoom = zoom,
                onOpenSubject = { worldId ->
                    activeWorldId = worldId
                    searchQuery = ""
                    filterMode = "all"
                },
                onStartAllExtraQuiz = {
                    scope.launch {
                        val extraMix = withContext(Dispatchers.Default) {
                            val filteredWorlds = when (overviewCategory) {
                                "gk" -> worlds.filter { bank.subjects.getOrNull(it.subjectIndex)?.isComp != true }
                                "comp" -> worlds.filter { bank.subjects.getOrNull(it.subjectIndex)?.isComp == true }
                                else -> worlds
                            }
                            SafarMindMapEngine.buildAllExtraSampleQuiz(filteredWorlds, limit = 25)
                        }
                        if (extraMix.isNotEmpty()) {
                            onStartQuiz("⚡ All Subjects Extra Qs", extraMix)
                        }
                    }
                },
                onStartAllWeakQuiz = {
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
                    if (weakQs.isNotEmpty()) {
                        onStartQuiz("🎯 All Subjects Weak Qs (${weakQs.size})", weakQs.shuffled())
                    }
                },
                onOpenHitInQuiz = { hit ->
                    val q = bank.byId[hit.node.sourceId]
                    if (q != null) {
                        onStartQuiz("${hit.worldTitle} · ${hit.chapterTitle}", listOf(q))
                    }
                },
            )
            return@Column
        }

        // DEEP SUBJECT MIND MAP VIEW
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
                        text = "${activeWorld.title} के फ़ैक्ट्स और माइंड मैप बन रहे हैं…",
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
                            fn.facts.any { it.lowercase().contains(qLower) } ||
                            fn.kvPairs.any { it.first.lowercase().contains(qLower) || it.second.lowercase().contains(qLower) }
                    }
            }
        }

        val allExtraQs = remember(map) { map.branches.flatMap { it.extraQuestions } }
        val allWeakQs = remember(map, bank) {
            map.branches.flatMap { br ->
                br.factNodes.filter { it.isWeak }.mapNotNull { bank.byId[it.sourceId] }
            }
        }

        val subjAiKey = "subj_${map.subjectIndex}"
        val displayedAiKey = activeAiTreeKey?.takeIf { aiMindMaps.containsKey(it) } ?: subjAiKey
        val activeAiTree = aiMindMaps[displayedAiKey]
        val isSubjAiGen = generatingMindMapKey == subjAiKey
        val isCompSubject = bank.subjects.getOrNull(map.subjectIndex)?.isComp == true

        // Auto-switch into AI Tree view once a new AI Mind Map finishes generating for this subject
        LaunchedEffect(aiMindMaps.size, activeAiTreeKey) {
            val k = activeAiTreeKey ?: subjAiKey
            if (aiMindMaps.containsKey(k) && useAiTree && selectedAiBranchId == null) {
                selectedAiBranchId = aiMindMaps[k]?.branches?.firstOrNull()?.let { "${k}_0" }
            }
        }

        if (treeMode && searchQuery.isBlank() && shownBranches.isNotEmpty()) {
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // AI Tree Brain Control Strip (visible right above the zoomable tree canvas!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (activeAiTree != null) {
                        SafarToolPill(
                            label = "✨ AI Tree",
                            highlight = useAiTree,
                            onClick = { useAiTree = true },
                            tag = "mindmap_toggle_ai_tree",
                        )
                        SafarToolPill(
                            label = "📚 Bank Tree",
                            highlight = !useAiTree,
                            onClick = { useAiTree = false },
                            tag = "mindmap_toggle_bank_tree",
                        )
                        if (activeAiTree.mcqs.isNotEmpty()) {
                            SafarToolPill(
                                label = "▶ AI Quiz (${activeAiTree.mcqs.size})",
                                highlight = true,
                                onClick = {
                                    onStartAiMcqsQuiz("✨ ${activeAiTree.title}", activeAiTree.mcqs, map.subjectIndex, 0, isCompSubject)
                                },
                                tag = "mindmap_play_ai_tree_mcqs",
                            )
                        }
                    }
                    SafarToolPill(
                        label = when {
                            isSubjAiGen -> "⏳ AI Tree बना रहा…"
                            aiMindMaps.containsKey(subjAiKey) -> "↻ Regen AI Tree"
                            else -> "🧠 AI Mind Map बनाएँ"
                        },
                        highlight = activeAiTree == null,
                        onClick = {
                            if (!isSubjAiGen) {
                                activeAiTreeKey = subjAiKey
                                useAiTree = true
                                onGenerateAiMindMap(subjAiKey, map.subjectIndex, -1, map.title)
                            }
                        },
                        tag = "mindmap_generate_subj_ai_tree",
                    )
                    if (generatingChapKey != null) {
                        SafarToolPill(label = "⏳ AI Facts बन रहे…", onClick = {})
                    }
                }

                if (!aiMindMapError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SafarColors.BadDark.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, SafarColors.BadOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .clickable(onClick = onDismissMindMapError),
                    ) {
                        Text(
                            text = "⚠ $aiMindMapError  (हटाने के लिए टैप करें)",
                            color = SafarColors.Ink,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                if (useAiTree && activeAiTree != null) {
                    val aiBranchSpecs = remember(activeAiTree) {
                        activeAiTree.branches.mapIndexed { bi, ab ->
                            val c = SafarColors.WorldColors[bi % SafarColors.WorldColors.size]
                            val leafNodes = ab.subNodes.mapIndexed { si, sn ->
                                TreeLeafSpec(
                                    id = "${activeAiTree.key}_${bi}_$si",
                                    label = sn.term,
                                    subLabel = sn.detail,
                                    color = c,
                                )
                            }
                            TreeBranchSpec(
                                id = "${activeAiTree.key}_$bi",
                                title = ab.title,
                                meta = ab.summary,
                                badge = "${ab.subNodes.size}",
                                color = c,
                                leaves = leafNodes,
                                progressPct = 100,
                            )
                        }
                    }
                    InteractiveMindMapTree(
                        rootTitle = "✨ ${activeAiTree.title}",
                        rootSubtitle = activeAiTree.centralSummary.ifBlank { "${activeAiTree.branches.size} AI शाखाएँ" },
                        rootColor = SafarColors.Gold,
                        branches = aiBranchSpecs,
                        selectedBranchId = selectedAiBranchId,
                        onSelectBranch = { selectedAiBranchId = it },
                        onOpenBranch = { selectedAiBranchId = it },
                        actionBar = { spec ->
                            val bi = spec.id.substringAfterLast("_").toIntOrNull() ?: 0
                            val ab = activeAiTree.branches.getOrNull(bi)
                            if (ab != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = ab.title,
                                        color = spec.color,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                    if (ab.memoryHook.isNotBlank()) {
                                        Text(
                                            text = "💡 Trick: ${ab.memoryHook}",
                                            color = SafarColors.Mint,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    if (ab.examTrap.isNotBlank()) {
                                        Text(
                                            text = "⚠ Trap: ${ab.examTrap}",
                                            color = SafarColors.BadOutline,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (activeAiTree.mcqs.isNotEmpty()) {
                                            SafarToolPill(
                                                label = "▶ Play AI Qs (${activeAiTree.mcqs.size})",
                                                highlight = true,
                                                onClick = {
                                                    onStartAiMcqsQuiz("✨ ${activeAiTree.title}", activeAiTree.mcqs, map.subjectIndex, 0, isCompSubject)
                                                },
                                            )
                                        }
                                        SafarToolPill(
                                            label = "📚 Bank Tree",
                                            onClick = { useAiTree = false },
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                } else {
                    val branchSpecs = remember(shownBranches) {
                        shownBranches.mapIndexed { idx, br ->
                            val c = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]
                            val leafList = if (br.topKvChips.isNotEmpty()) {
                                br.topKvChips.take(8).mapIndexed { li, (k, v) ->
                                    TreeLeafSpec(
                                        id = "${br.key}_kv_$li",
                                        label = k,
                                        subLabel = v,
                                        color = c,
                                    )
                                }
                            } else {
                                br.factNodes.take(6).mapIndexed { li, fn ->
                                    TreeLeafSpec(
                                        id = "${br.key}_f_$li",
                                        label = fn.answer,
                                        subLabel = fn.prompt,
                                        color = c,
                                    )
                                }
                            }
                            TreeBranchSpec(
                                id = br.key,
                                title = br.title,
                                meta = "${br.questionCount}Q · ${br.totalFacts} फ़ैक्ट्स · ⚡${br.extraQuestions.size}",
                                badge = "${br.masteryPct}%",
                                color = c,
                                leaves = leafList,
                                progressPct = br.masteryPct,
                            )
                        }
                    }
                    InteractiveMindMapTree(
                        rootTitle = map.title,
                        rootSubtitle = "${map.branches.size} अध्याय · ${map.totalFacts} फ़ैक्ट्स",
                        rootColor = SafarColors.WorldColors[activeWorld.colorIndex % SafarColors.WorldColors.size],
                        branches = branchSpecs,
                        selectedBranchId = selectedTreeBranchKey,
                        onSelectBranch = { selectedTreeBranchKey = it },
                        onOpenBranch = { bKey ->
                            expandedKey = bKey
                            treeMode = false
                        },
                        actionBar = { spec ->
                            val br = shownBranches.firstOrNull { it.key == spec.id }
                            if (br != null) {
                                val aiPackKey = "${map.subjectIndex}_${br.chapterIndex}"
                                val chapAiKey = "chap_${map.subjectIndex}_${br.chapterIndex}"
                                val brAiPack = progress.aiChapterPacks[aiPackKey]
                                val brAiTree = aiMindMaps[chapAiKey]
                                val isAiGen = generatingChapKey == aiPackKey
                                val isChapTreeGen = generatingMindMapKey == chapAiKey
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SafarToolPill(
                                        label = "▶ Quiz",
                                        highlight = true,
                                        onClick = {
                                            val qs = br.factNodes.mapNotNull { bank.byId[it.sourceId] }
                                            if (qs.isNotEmpty()) onStartQuiz("${br.title} (${qs.size}Q)", qs.shuffled())
                                        },
                                    )
                                    if (br.extraQuestions.isNotEmpty()) {
                                        SafarToolPill(
                                            label = "⚡ Extra (${br.extraQuestions.size})",
                                            onClick = { onStartQuiz("⚡ ${br.title} Extra Qs", br.extraQuestions.shuffled()) },
                                        )
                                    }
                                    SafarToolPill(
                                        label = when {
                                            isChapTreeGen -> "⏳ AI Tree…"
                                            brAiTree != null -> "✨ AI Tree"
                                            else -> "🧠 AI Tree"
                                        },
                                        onClick = {
                                            if (brAiTree != null) {
                                                activeAiTreeKey = chapAiKey
                                                useAiTree = true
                                                selectedAiBranchId = "${chapAiKey}_0"
                                            } else if (!isChapTreeGen) {
                                                activeAiTreeKey = chapAiKey
                                                useAiTree = true
                                                onGenerateAiMindMap(chapAiKey, map.subjectIndex, br.chapterIndex, map.title)
                                            }
                                        },
                                    )
                                    SafarToolPill(
                                        label = if (isAiGen) "⏳ AI…" else "✨ AI Facts",
                                        onClick = { if (!isAiGen) onGenerateAiPack(map.subjectIndex, br.chapterIndex) },
                                    )
                                    if (brAiPack != null && brAiPack.mcqs.isNotEmpty()) {
                                        SafarToolPill(
                                            label = "▶ AI Qs (${brAiPack.mcqs.size})",
                                            highlight = true,
                                            onClick = {
                                                onStartAiMcqsQuiz("✨ ${br.title} AI Qs", brAiPack.mcqs, map.subjectIndex, br.chapterIndex, isCompSubject)
                                            },
                                        )
                                    }
                                    SafarToolPill(
                                        label = "📋 Details",
                                        onClick = {
                                            expandedKey = br.key
                                            treeMode = false
                                        },
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
            return@Column
        }

        val density = LocalDensity.current
        val listSwipeThresholdPx = remember(density) { with(density) { 84.dp.toPx() } }
        val activeWorldIdx = remember(worlds, activeWorld.id) {
            worlds.indexOfFirst { it.id == activeWorld.id }
        }
        var listDragTotalPx by remember(activeWorld.id) { mutableFloatStateOf(0f) }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .pointerInput(activeWorld.id, worlds.size, searchQuery) {
                    if (searchQuery.isNotBlank()) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { listDragTotalPx = 0f },
                        onDragCancel = { listDragTotalPx = 0f },
                        onDragEnd = {
                            val total = listDragTotalPx
                            listDragTotalPx = 0f
                            if (total < -listSwipeThresholdPx && activeWorldIdx >= 0 && activeWorldIdx + 1 < worlds.size) {
                                activeWorldId = worlds[activeWorldIdx + 1].id
                                searchQuery = ""
                                filterMode = "all"
                            } else if (total > listSwipeThresholdPx && activeWorldIdx > 0) {
                                activeWorldId = worlds[activeWorldIdx - 1].id
                                searchQuery = ""
                                filterMode = "all"
                            } else if (total > listSwipeThresholdPx && activeWorldIdx == 0) {
                                activeWorldId = null
                                searchQuery = ""
                                filterMode = "all"
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            listDragTotalPx += dragAmount
                        },
                    )
                },
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ROOT SUBJECT MIND MAP CARD
            item {
                val rootAccent = SafarColors.WorldColors[activeWorld.colorIndex % SafarColors.WorldColors.size]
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
                                        onStartQuiz("${map.title} · Extra Qs (${allExtraQs.size})", allExtraQs.shuffled())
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
                                        onStartQuiz("${map.title} · Weak (${allWeakQs.size})", allWeakQs.shuffled())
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
                        placeholder = { Text("${map.title} फ़ैक्ट्स में खोजें…", color = SafarColors.Muted) },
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
                val chapAiKey = "chap_${map.subjectIndex}_${br.chapterIndex}"
                val aiPack = progress.aiChapterPacks[aiPackKey]
                val chapAiTree = aiMindMaps[chapAiKey]
                val isAiGenerating = generatingChapKey == aiPackKey
                val isChapTreeGen = generatingMindMapKey == chapAiKey

                MindMapBranchCard(
                    branch = br,
                    branchColor = branchColor,
                    isExpanded = isExpanded,
                    isLast = idx == shownBranches.lastIndex,
                    filterMode = filterMode,
                    searchQuery = qLower,
                    aiPack = aiPack,
                    hasAiTree = chapAiTree != null,
                    isAiGenerating = isAiGenerating,
                    isAiTreeGenerating = isChapTreeGen,
                    onToggleExpand = {
                        expandedKey = if (isExpanded) null else br.key
                    },
                    onQuizChapter = {
                        val qs = br.factNodes.mapNotNull { bank.byId[it.sourceId] }
                        if (qs.isNotEmpty()) onStartQuiz("${br.title} (${qs.size}Q)", qs.shuffled())
                    },
                    onQuizExtra = {
                        if (br.extraQuestions.isNotEmpty()) {
                            onStartQuiz("⚡ ${br.title} Extra Qs", br.extraQuestions.shuffled())
                        }
                    },
                    onGenerateAi = { onGenerateAiPack(map.subjectIndex, br.chapterIndex) },
                    onOpenOrGenerateAiTree = {
                        activeAiTreeKey = chapAiKey
                        useAiTree = true
                        treeMode = true
                        if (chapAiTree != null) {
                            selectedAiBranchId = "${chapAiKey}_0"
                        } else if (!isChapTreeGen) {
                            onGenerateAiMindMap(chapAiKey, map.subjectIndex, br.chapterIndex, map.title)
                        }
                    },
                    onPlayAiMcqs = { mcqs ->
                        onStartAiMcqsQuiz("✨ ${br.title} AI Qs", mcqs, map.subjectIndex, br.chapterIndex, isCompSubject)
                    },
                    onSaveAiMcq = { mcq ->
                        onSaveAiMcq("mm_${map.subjectIndex}_${br.chapterIndex}", map.subjectIndex, br.chapterIndex, isCompSubject, mcq)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AllSubjectsOverviewContent(
    worlds: List<SafarWorld>,
    overviews: List<SubjectOverviewSummary>,
    isLoading: Boolean,
    category: String,
    onCategoryChange: (String) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    searchHits: List<GlobalFactHit>,
    isSearching: Boolean,
    zoom: Float,
    onOpenSubject: (String) -> Unit,
    onStartAllExtraQuiz: () -> Unit,
    onStartAllWeakQuiz: () -> Unit,
    onOpenHitInQuiz: (GlobalFactHit) -> Unit,
) {
    if (isLoading && overviews.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(color = SafarColors.Gold)
                Text(
                    text = "सभी ${worlds.size} विषयों का Complete Mind Map बन रहा है…",
                    color = SafarColors.Muted,
                    fontSize = 14.sp,
                )
            }
        }
        return
    }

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
    val gkCount = remember(overviews) { overviews.count { !it.isComp } }
    val compCount = remember(overviews) { overviews.count { it.isComp } }
    val weakSubjCount = remember(overviews) { overviews.count { it.weakCount > 0 } }

    val totalChapters = remember(filtered) { filtered.sumOf { it.chapterCount } }
    val totalQs = remember(filtered) { filtered.sumOf { it.totalQuestions } }
    val totalFacts = remember(filtered) { filtered.sumOf { it.totalFacts } }
    val totalExtra = remember(filtered) { filtered.sumOf { it.totalExtraQs } }
    val totalWeak = remember(filtered) { filtered.sumOf { it.weakCount } }
    val totalMastered = remember(filtered) { filtered.sumOf { it.masteredCount } }
    val masteredPct = if (totalQs > 0) ((totalMastered * 100f) / totalQs.toFloat()).toInt().coerceIn(0, 100) else 0

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // MASTER ROOT MIND MAP HERO CARD
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(2.dp, SafarColors.Gold.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "MASTER ROOT · ALL SUBJECTS MIND MAP",
                            color = SafarColors.Gold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                        )
                        Text(
                            text = "${filtered.size} विषय · $totalChapters अध्याय · $totalFacts फ़ैक्ट्स",
                            color = SafarColors.Ink,
                            fontSize = (21f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "कुल सवाल: $totalQs · Extra Qs: $totalExtra+ · पक्के: $masteredPct% · Weak: $totalWeak",
                            color = SafarColors.Muted,
                            fontSize = (13f * zoom).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(SafarColors.Border),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((masteredPct / 100f).coerceIn(0f, 1f))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SafarColors.Mint),
                            )
                        }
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
                                    .clickable(enabled = totalExtra > 0, onClick = onStartAllExtraQuiz)
                                    .testTag("mindmap_master_extra_quiz"),
                            ) {
                                Text(
                                    text = "⚡ All Extra Qs",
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
                                    .clickable(enabled = totalWeak > 0, onClick = onStartAllWeakQuiz)
                                    .testTag("mindmap_master_weak_quiz"),
                            ) {
                                Text(
                                    text = "🎯 Weak ($totalWeak)",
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

            // GLOBAL CROSS-SUBJECT SEARCH + CATEGORY FILTER CHIPS
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("सभी 20 विषयों में खोजें (जैसे अनुच्छेद 32, विटामिन, Ctrl)…", color = SafarColors.Muted) },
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mindmap_global_search"),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafarToolPill("सभी (${overviews.size})", highlight = category == "all", onClick = { onCategoryChange("all") })
                        SafarToolPill("GK ($gkCount)", highlight = category == "gk", onClick = { onCategoryChange("gk") })
                        SafarToolPill("Computer ($compCount)", highlight = category == "comp", onClick = { onCategoryChange("comp") })
                        SafarToolPill("Weak वाले ($weakSubjCount)", highlight = category == "weak", onClick = { onCategoryChange("weak") })
                    }
                }
            }

            // GLOBAL SEARCH RESULTS MODE
            if (searchQuery.trim().length >= 2) {
                if (isSearching) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(color = SafarColors.Gold, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("  सभी विषयों में खोज रहे हैं…", color = SafarColors.Muted, fontSize = 13.sp)
                        }
                    }
                } else if (searchHits.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = SafarColors.Card,
                            border = BorderStroke(1.dp, SafarColors.Border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "\"${searchQuery.trim()}\" के लिए कोई फ़ैक्ट नहीं मिला। कोई और शब्द लिखकर देखें।",
                                color = SafarColors.Muted,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                } else {
                    item {
                        Text(
                            text = "मिले परिणाम: ${searchHits.size}${if (searchHits.size == 50) "+" else ""}",
                            color = SafarColors.Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    itemsIndexed(
                        items = searchHits,
                        key = { idx, hit -> "${hit.worldId}_${hit.node.sourceId}_$idx" },
                    ) { _, hit ->
                        val badgeColor = SafarColors.WorldColors[hit.colorIndex % SafarColors.WorldColors.size]
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = SafarColors.Card,
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onOpenHitInQuiz(hit) },
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = "${hit.worldTitle} · ${hit.chapterTitle}",
                                    color = badgeColor,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = hit.node.prompt,
                                    color = SafarColors.Ink,
                                    fontSize = (13.5f * zoom).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "✓ ${hit.node.answer}",
                                    color = SafarColors.Mint,
                                    fontSize = (13f * zoom).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                hit.node.facts.take(3).forEach { f ->
                                    Text(
                                        text = "  ↳ $f",
                                        color = SafarColors.Muted,
                                        fontSize = (12f * zoom).sp,
                                        lineHeight = (17f * zoom).sp,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // COMPLETE ALL-SUBJECTS TREE BRANCH LIST
                if (filtered.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = SafarColors.Card,
                            border = BorderStroke(1.dp, SafarColors.Border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "इस फ़िल्टर में अभी कोई विषय नहीं है। \"सभी\" चुनकर पूरा Mind Map देखें।",
                                color = SafarColors.Muted,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filtered,
                        key = { _, item -> "mm_ov_${item.worldId}" },
                    ) { idx, ov ->
                        val branchColor = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]
                        SubjectOverviewBranchCard(
                            summary = ov,
                            branchColor = branchColor,
                            isLast = idx == filtered.lastIndex,
                            zoom = zoom,
                            onClick = { onOpenSubject(ov.worldId) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectOverviewBranchCard(
    summary: SubjectOverviewSummary,
    branchColor: Color,
    isLast: Boolean,
    zoom: Float,
    onClick: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .width(26.dp)
                .height(104.dp),
        ) {
            val spineX = size.width * 0.35f
            val midY = size.height * 0.48f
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

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SafarColors.Card,
            border = BorderStroke(1.5.dp, branchColor.copy(alpha = 0.65f)),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onClick)
                .testTag("mindmap_overview_${summary.worldId}"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                                text = summary.title,
                                color = SafarColors.Ink,
                                fontSize = (17f * zoom).sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "${summary.chapterCount} अध्याय · ${summary.totalQuestions} सवाल · ${summary.totalFacts} फ़ैक्ट्स · ⚡ ${summary.totalExtraQs} Extra",
                            color = SafarColors.Muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = branchColor.copy(alpha = 0.22f),
                        modifier = Modifier.padding(start = 6.dp),
                    ) {
                        Text(
                            text = if (summary.isComp) "COMP" else "GK",
                            color = branchColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                // Mastery bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(SafarColors.Border),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((summary.masteredPct / 100f).coerceIn(0f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(branchColor),
                        )
                    }
                    Text(
                        text = "${summary.masteredPct}%",
                        color = SafarColors.Mint,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (summary.weakCount > 0) {
                        Text(
                            text = "· ${summary.weakCount} weak",
                            color = SafarColors.Pink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Sub-branch preview chips (chapters + key=value teaser)
                if (summary.previewKvChips.isNotEmpty() || summary.previewChapters.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        summary.previewKvChips.take(2).forEach { (k, v) ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SafarColors.Pill,
                                border = BorderStroke(1.dp, branchColor.copy(alpha = 0.45f)),
                            ) {
                                Text(
                                    text = "$k = $v",
                                    color = SafarColors.Gold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                        summary.previewChapters.take(2).forEach { ch ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SafarColors.Bg.copy(alpha = 0.7f),
                            ) {
                                Text(
                                    text = "↳ $ch",
                                    color = SafarColors.Muted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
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
    hasAiTree: Boolean,
    isAiGenerating: Boolean,
    isAiTreeGenerating: Boolean,
    onToggleExpand: () -> Unit,
    onQuizChapter: () -> Unit,
    onQuizExtra: () -> Unit,
    onGenerateAi: () -> Unit,
    onOpenOrGenerateAiTree: () -> Unit,
    onPlayAiMcqs: (List<AiGeneratedMcq>) -> Unit,
    onSaveAiMcq: (AiGeneratedMcq) -> Unit,
) {
    val zoom = LocalSafarZoom.current
    Row(modifier = Modifier.fillMaxWidth()) {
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
                    .minimumInteractiveComponentSize()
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
                                fontSize = 12.sp,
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

                    if (branch.topKvChips.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            branch.topKvChips.take(if (isExpanded) 12 else 4).forEach { (k, v) ->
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
                                    label = when {
                                        isAiTreeGenerating -> "⏳ AI Tree…"
                                        hasAiTree -> "✨ Open AI Tree"
                                        else -> "🧠 AI Tree"
                                    },
                                    onClick = onOpenOrGenerateAiTree,
                                )
                                SafarToolPill(
                                    label = if (isAiGenerating) "⏳ AI बना रहा…" else "✨ AI Extra Facts & Qs",
                                    onClick = { if (!isAiGenerating) onGenerateAi() },
                                    tag = "mindmap_ai_${branch.chapterIndex}",
                                )
                            }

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
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "✨ AI स्प्लिट फ़ैक्ट्स व Extra Qs",
                                                color = SafarColors.Mint,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (pack.mcqs.isNotEmpty()) {
                                                SafarToolPill(
                                                    label = "▶ Quiz (${pack.mcqs.size})",
                                                    highlight = true,
                                                    onClick = { onPlayAiMcqs(pack.mcqs) },
                                                )
                                            }
                                        }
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
                                    fn.facts.any { it.lowercase().contains(searchQuery) } ||
                                    fn.kvPairs.any { it.first.lowercase().contains(searchQuery) || it.second.lowercase().contains(searchQuery) }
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
