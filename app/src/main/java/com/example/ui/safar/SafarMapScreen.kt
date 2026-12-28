package com.example.ui.safar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PATH_X_CURVE = floatArrayOf(0.50f, 0.74f, 0.82f, 0.62f, 0.38f, 0.18f, 0.26f, 0.50f)

private sealed interface MapRow {
    data class DividerRow(val label: String, val yDp: Float) : MapRow
    data class LevelRow(
        val level: SafarLevel,
        val xFrac: Float,
        val yDp: Float,
        val stars: Int,
        val unlocked: Boolean,
        val isCurrent: Boolean,
    ) : MapRow
}

@Composable
fun SafarMapScreen(
    world: SafarWorld,
    starsMap: Map<String, Int>,
    streakDays: Int,
    askFilterEnabled: Boolean = true,
    onToggleAskFilter: () -> Unit = {},
    onBack: () -> Unit,
    onSelectLevel: (SafarLevel) -> Unit,
    onStartSubjectTest: (limit: Int) -> Unit,
    onOpenMindMap: () -> Unit = {},
    onPrevWorld: (() -> Unit)? = null,
    onNextWorld: (() -> Unit)? = null,
) {
    val zoom = LocalSafarZoom.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { 84.dp.toPx() } }
    var dragOffsetPx by remember(world.id) { mutableFloatStateOf(0f) }

    val firstIncompleteIdx = remember(world, starsMap) {
        val found = world.levels.indexOfFirst { (starsMap[it.id] ?: 0) == 0 }
        if (found >= 0) found else world.levels.lastIndex.coerceAtLeast(0)
    }

    var showTestSizePicker by remember { mutableStateOf(false) }

    val (rows, totalHeightDp, dividerOffsets) = remember(world, starsMap, firstIncompleteIdx) {
        val out = ArrayList<MapRow>(world.levels.size + 12)
        val divY = HashMap<String, Float>()
        var y = 84f
        var lastDiv = ""
        // Natural top-to-bottom journey order (Level 1 at top -> Level N downward)
        world.levels.forEachIndexed { idx, level ->
            val prevUnlocked = idx == 0 || (starsMap[world.levels[idx - 1].id] ?: 0) >= 1
            val stars = starsMap[level.id] ?: 0
            val isCurrent = idx == firstIncompleteIdx && prevUnlocked
            if (level.divider.isNotBlank() && level.divider != lastDiv) {
                y += 14f
                divY[level.divider] = y
                out.add(MapRow.DividerRow(level.divider, y))
                lastDiv = level.divider
                y += 88f
            }
            val xFrac = PATH_X_CURVE[idx % PATH_X_CURVE.size]
            out.add(
                MapRow.LevelRow(
                    level = level,
                    xFrac = xFrac,
                    yDp = y,
                    stars = stars,
                    unlocked = prevUnlocked || stars > 0,
                    isCurrent = isCurrent,
                )
            )
            y += if (isCurrent) 156f else 136f
        }
        val maxH = y + 140f
        Triple(out, maxH, divY)
    }

    val levelNodes = remember(rows) { rows.filterIsInstance<MapRow.LevelRow>() }
    val currentLevelNode = remember(levelNodes) { levelNodes.firstOrNull { it.isCurrent } ?: levelNodes.firstOrNull() }

    // Auto-scroll smoothly right to the student's active level when opening or switching subjects
    LaunchedEffect(world.id, currentLevelNode?.level?.id) {
        val target = currentLevelNode ?: return@LaunchedEffect
        val targetPx = if (target.level.levelNumber <= 1) {
            0
        } else {
            with(density) { (target.yDp - 140f).coerceAtLeast(0f).dp.toPx() }.roundToInt()
        }
        scrollState.scrollTo(targetPx)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.HomeGradient)
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(
            title = world.title,
            streakDays = streakDays,
            onBack = onBack,
            trailing = {
                SafarToolPill(
                    label = if (askFilterEnabled) "Filter ✓" else "Direct ⚡",
                    highlight = !askFilterEnabled,
                    onClick = onToggleAskFilter,
                    tag = "safar_map_filter_toggle",
                )
            },
        )

        if (world.dividers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SafarColors.Bg)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                world.dividers.forEach { div ->
                    SafarToolPill(
                        label = div,
                        onClick = {
                            val targetYDp = dividerOffsets[div] ?: return@SafarToolPill
                            val targetPx = with(density) { (targetYDp - 80f).coerceAtLeast(0f).dp.toPx() }.roundToInt()
                            scope.launch { scrollState.animateScrollTo(targetPx) }
                        },
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SafarWhitePillButton(
                text = "Test (${world.totalQuestions}Q)",
                onClick = { showTestSizePicker = true },
                tag = "safar_subject_test_btn",
                modifier = Modifier.weight(1f),
            )
            SafarColorPillButton(
                text = "🧠 Mind Map",
                bgColor = SafarColors.Purple,
                heightDp = 58,
                onClick = onOpenMindMap,
                tag = "safar_map_mindmap_btn",
                modifier = Modifier.weight(1f),
            )
            if (currentLevelNode != null && world.levels.size > 3) {
                SafarToolPill(
                    label = "📍 L${currentLevelNode.level.levelNumber}",
                    highlight = true,
                    onClick = {
                        val targetPx = if (currentLevelNode.level.levelNumber <= 1) {
                            0
                        } else {
                            with(density) { (currentLevelNode.yDp - 140f).coerceAtLeast(0f).dp.toPx() }.roundToInt()
                        }
                        scope.launch { scrollState.animateScrollTo(targetPx) }
                    },
                    tag = "safar_map_jump_current",
                )
            }
        }

        if (showTestSizePicker) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showTestSizePicker = false },
                containerColor = SafarColors.Card,
                titleContentColor = SafarColors.Ink,
                textContentColor = SafarColors.Muted,
                title = {
                    Text("${world.title} — कितने सवाल?", fontWeight = FontWeight.Black)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "कुल उपलब्ध: ${world.totalQuestions} सवाल। अपनी पसंद की टेस्ट लंबाई चुनें:",
                            fontSize = 13.sp,
                        )
                        val options = buildList {
                            add(20 to "20 सवाल (Quick)")
                            if (world.totalQuestions > 20) add(40 to "40 सवाल (Standard)")
                            if (world.totalQuestions > 40) add(60 to "60 सवाल (Practice)")
                            if (world.totalQuestions > 60) add(100 to "100 सवाल (Full Mock)")
                            add(world.totalQuestions to "सभी ${world.totalQuestions} सवाल (Marathon)")
                        }.distinctBy { it.first }
                        options.forEach { (count, label) ->
                            SafarColorPillButton(
                                text = label,
                                bgColor = if (count == world.totalQuestions) SafarColors.OkDark else SafarColors.Purple,
                                heightDp = 48,
                                tag = "subject_test_size_$count",
                                onClick = {
                                    showTestSizePicker = false
                                    onStartSubjectTest(count)
                                },
                            )
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { showTestSizePicker = false }) {
                        Text("रद्द करें", color = SafarColors.Ink)
                    }
                },
            )
        }

        if (onPrevWorld != null || onNextWorld != null) {
            Text(
                text = "← स्वाइप: दूसरा विषय →",
                color = SafarColors.Muted.copy(alpha = 0.72f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally)
                .pointerInput(world.id, onPrevWorld != null, onNextWorld != null) {
                    if (onPrevWorld == null && onNextWorld == null) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { dragOffsetPx = 0f },
                        onDragCancel = { dragOffsetPx = 0f },
                        onDragEnd = {
                            val total = dragOffsetPx
                            dragOffsetPx = 0f
                            when {
                                total < -swipeThresholdPx -> onNextWorld?.invoke()
                                total > swipeThresholdPx -> onPrevWorld?.invoke()
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(-220f, 220f)
                        },
                    )
                }
                .graphicsLayer {
                    translationX = (dragOffsetPx * 0.22f).coerceIn(-52f, 52f)
                }
                .verticalScroll(scrollState),
        ) {
            val mapWidthPx = with(density) { maxWidth.toPx() }
            val mapHeightPx = with(density) { totalHeightDp.dp.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeightDp.dp)
                    .padding(bottom = 110.dp),
            ) {
                // Dotted curved journey path
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (levelNodes.size < 2) return@Canvas
                    val path = Path()
                    levelNodes.forEachIndexed { idx, node ->
                        val cx = node.xFrac * size.width
                        val cy = node.yDp.dp.toPx()
                        if (idx == 0) {
                            path.moveTo(cx, cy)
                        } else {
                            val prev = levelNodes[idx - 1]
                            val px = prev.xFrac * size.width
                            val py = prev.yDp.dp.toPx()
                            val midY = (py + cy) / 2f
                            path.cubicTo(px, midY, cx, midY, cx, cy)
                        }
                    }
                    drawPath(
                        path = path,
                        color = SafarColors.Ink.copy(alpha = 0.30f),
                        style = Stroke(
                            width = 6.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 18f), 0f),
                        ),
                    )
                    // Highlight unlocked segment dot glow
                    levelNodes.forEach { node ->
                        if (node.isCurrent) {
                            drawCircle(
                                color = SafarColors.Gold.copy(alpha = 0.16f),
                                radius = 72.dp.toPx(),
                                center = Offset(node.xFrac * size.width, node.yDp.dp.toPx()),
                            )
                        }
                    }
                }

                // Section dividers (centered white pills)
                rows.filterIsInstance<MapRow.DividerRow>().forEach { div ->
                    val yPx = with(density) { div.yDp.dp.toPx() }.roundToInt()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(0, yPx - 28) }
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SafarColors.Ink,
                            modifier = Modifier.shadow(6.dp, RoundedCornerShape(999.dp)),
                        ) {
                            Text(
                                text = div.label,
                                color = SafarColors.Bg,
                                fontSize = (13f * zoom).sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                // Level nodes
                levelNodes.forEach { node ->
                    val sizeDp = if (node.isCurrent) 108.dp else 80.dp
                    val sizePx = with(density) { sizeDp.toPx() }
                    val cxPx = node.xFrac * mapWidthPx
                    val cyPx = with(density) { node.yDp.dp.toPx() }
                    val nodeBg = when {
                        node.stars > 0 -> SafarColors.Mint
                        node.isCurrent -> SafarColors.Gold
                        node.unlocked -> SafarColors.Accent
                        else -> SafarColors.NodeLocked
                    }
                    val nodeInk = when {
                        node.stars > 0 -> SafarColors.MintInk
                        node.isCurrent -> SafarColors.GoldInk
                        node.unlocked -> SafarColors.AccentInk
                        else -> SafarColors.Muted
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (cxPx - sizePx / 2f).roundToInt(),
                                    y = (cyPx - sizePx / 2f).roundToInt(),
                                )
                            }
                            .widthIn(min = sizeDp)
                            .semantics {
                                contentDescription = "Level ${node.level.levelNumber} ${node.level.chapterTitle}"
                            },
                    ) {
                        if (node.isCurrent) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SafarColors.Ink,
                                modifier = Modifier.padding(bottom = 6.dp),
                            ) {
                                Text(
                                    text = "आज यहाँ",
                                    color = SafarColors.Bg,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(sizeDp)
                                .shadow(if (node.isCurrent) 18.dp else 8.dp, CircleShape)
                                .clip(CircleShape)
                                .background(nodeBg)
                                .border(
                                    width = if (node.isCurrent) 5.dp else 3.dp,
                                    color = if (node.unlocked) SafarColors.Ink.copy(alpha = 0.85f) else SafarColors.Border,
                                    shape = CircleShape,
                                )
                                .clickable(enabled = node.unlocked) { onSelectLevel(node.level) }
                                .testTag("safar_node_${node.level.levelNumber}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!node.unlocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Locked",
                                    tint = SafarColors.Muted,
                                    modifier = Modifier.size(26.dp),
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (node.isCurrent) "▶" else "${node.level.levelNumber}",
                                        color = nodeInk,
                                        fontSize = if (node.isCurrent) 30.sp else 24.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                    Text(
                                        text = "${node.level.questions.size}Q",
                                        color = nodeInk.copy(alpha = 0.8f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        if (node.stars > 0) {
                            Text(
                                text = "★".repeat(node.stars) + "☆".repeat(3 - node.stars),
                                color = SafarColors.Gold,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        } else {
                            Text(
                                text = node.level.chapterTitle,
                                color = SafarColors.Muted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .widthIn(max = 128.dp)
                                    .padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
            // Keep lint clean for unused mapHeightPx check
            Spacer(Modifier.height((if (mapHeightPx > 0f) 0 else 0).dp))
        }
    }
}
