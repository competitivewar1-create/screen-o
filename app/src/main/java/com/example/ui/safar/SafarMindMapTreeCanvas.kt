package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Interactive zoomable & pannable branching Tree Mind Map (root center -> curved Bezier
 * branches radiating left & right -> dynamically sized, non-clipping expandable leaf nodes).
 */
data class TreeLeafSpec(
    val id: String,
    val label: String,
    val subLabel: String = "",
    val color: Color,
)

data class TreeBranchSpec(
    val id: String,
    val title: String,
    val meta: String,
    val badge: String,
    val color: Color,
    val leaves: List<TreeLeafSpec>,
    val progressPct: Int = 0,
)

private fun estimateWrappedLines(text: String, charsPerLine: Float): Int {
    if (text.isBlank()) return 0
    return text.split('\n').sumOf { part ->
        val trimmed = part.trim()
        if (trimmed.isEmpty()) 0
        else ceil(trimmed.length / charsPerLine).toInt().coerceAtLeast(1)
    }.coerceAtLeast(1)
}

@Composable
fun InteractiveMindMapTree(
    rootTitle: String,
    rootSubtitle: String,
    rootColor: Color,
    branches: List<TreeBranchSpec>,
    selectedBranchId: String?,
    onSelectBranch: (String?) -> Unit,
    onOpenBranch: (String) -> Unit,
    modifier: Modifier = Modifier,
    actionBar: (@Composable (TreeBranchSpec) -> Unit)? = null,
) {
    val density = LocalDensity.current
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(rootTitle) { mutableFloatStateOf(0.86f) }
    var panOffset by remember(rootTitle) { mutableStateOf(Offset.Zero) }
    var selectedLeaf by remember(rootTitle, selectedBranchId) { mutableStateOf<TreeLeafSpec?>(null) }

    // Split branches symmetrically left and right around the central root trunk
    val leftBranches = remember(branches) { branches.filterIndexed { i, _ -> i % 2 == 0 } }
    val rightBranches = remember(branches) { branches.filterIndexed { i, _ -> i % 2 == 1 } }

    // Generous widths + dynamic heights so Devanagari & English text NEVER clips on expand
    val rootW = 258f
    val nodeW = 248f
    val leafW = 264f
    val hGap1 = 108f // root -> branch horizontal curve span
    val hGap2 = 82f  // branch -> leaf horizontal curve span
    val vPad = 64f
    val leafGap = 14f
    val branchGap = 24f

    fun rootHeightDp(): Float {
        val titleLines = estimateWrappedLines(rootTitle, 18f).coerceAtMost(3)
        val subLines = estimateWrappedLines(rootSubtitle, 28f).coerceAtMost(3)
        return max(106f, 28f + titleLines * 24f + subLines * 17f)
    }

    fun branchNodeHeightDp(b: TreeBranchSpec): Float {
        val titleLines = estimateWrappedLines(b.title, 20f).coerceAtMost(3)
        val metaLines = estimateWrappedLines(b.meta, 26f).coerceAtMost(3)
        return max(84f, 24f + titleLines * 20f + metaLines * 16f)
    }

    fun leafNodeHeightDp(l: TreeLeafSpec): Float {
        val labelLines = estimateWrappedLines(l.label, 25f).coerceAtMost(4)
        val subLines = if (l.subLabel.isNotBlank()) estimateWrappedLines(l.subLabel, 28f).coerceAtMost(5) else 0
        val gap = if (subLines > 0) 4f else 0f
        return max(58f, 18f + labelLines * 18f + gap + subLines * 16f)
    }

    val rootH = remember(rootTitle, rootSubtitle) { rootHeightDp() }

    fun branchBlockHeight(b: TreeBranchSpec): Float {
        val ownH = branchNodeHeightDp(b) + branchGap
        if (b.id != selectedBranchId || b.leaves.isEmpty()) return ownH
        val shown = b.leaves.take(10)
        val leavesH = shown.sumOf { leafNodeHeightDp(it).toDouble() }.toFloat() +
            (shown.size - 1).coerceAtLeast(0) * leafGap + 24f
        return max(ownH, leavesH)
    }

    val leftTotalH = leftBranches.sumOf { branchBlockHeight(it).toDouble() }.toFloat()
    val rightTotalH = rightBranches.sumOf { branchBlockHeight(it).toDouble() }.toFloat()
    val treeHeightDp = max(max(leftTotalH, rightTotalH) + vPad * 2f, 560f)
    val halfWidthDp = (rootW / 2f) + hGap1 + nodeW + hGap2 + leafW + 64f
    val treeWidthDp = halfWidthDp * 2f
    val rootCx = treeWidthDp / 2f
    val rootCy = treeHeightDp / 2f

    data class PlacedLeaf(
        val spec: TreeLeafSpec,
        val cx: Float,
        val cy: Float,
        val heightDp: Float,
        val parentEdgeX: Float,
        val parentEdgeY: Float,
    )

    data class PlacedBranch(
        val spec: TreeBranchSpec,
        val isLeft: Boolean,
        val cx: Float,
        val cy: Float,
        val heightDp: Float,
        val edgeToRootX: Float,
        val edgeToLeafX: Float,
        val leaves: List<PlacedLeaf>,
    )

    val placedBranches = remember(branches, selectedBranchId, treeHeightDp, treeWidthDp) {
        val out = ArrayList<PlacedBranch>(branches.size)

        fun placeSide(list: List<TreeBranchSpec>, isLeft: Boolean, totalH: Float) {
            var cursorY = rootCy - totalH / 2f
            for (b in list) {
                val bH = branchNodeHeightDp(b)
                val blockH = branchBlockHeight(b)
                val cy = cursorY + blockH / 2f
                val cx = if (isLeft) {
                    rootCx - rootW / 2f - hGap1 - nodeW / 2f
                } else {
                    rootCx + rootW / 2f + hGap1 + nodeW / 2f
                }
                val edgeToRootX = if (isLeft) cx + nodeW / 2f else cx - nodeW / 2f
                val edgeToLeafX = if (isLeft) cx - nodeW / 2f else cx + nodeW / 2f

                val placedLeaves = ArrayList<PlacedLeaf>()
                if (b.id == selectedBranchId && b.leaves.isNotEmpty()) {
                    val shown = b.leaves.take(10)
                    val heights = shown.map(::leafNodeHeightDp)
                    val leavesTotalH = heights.sum() + (shown.size - 1).coerceAtLeast(0) * leafGap
                    var lyTop = cy - leavesTotalH / 2f
                    val lcx = if (isLeft) {
                        edgeToLeafX - hGap2 - leafW / 2f
                    } else {
                        edgeToLeafX + hGap2 + leafW / 2f
                    }
                    shown.forEachIndexed { idx, leaf ->
                        val lh = heights[idx]
                        placedLeaves.add(PlacedLeaf(leaf, lcx, lyTop + lh / 2f, lh, edgeToLeafX, cy))
                        lyTop += lh + leafGap
                    }
                }
                out.add(PlacedBranch(b, isLeft, cx, cy, bH, edgeToRootX, edgeToLeafX, placedLeaves))
                cursorY += blockH
            }
        }

        placeSide(leftBranches, true, leftTotalH)
        placeSide(rightBranches, false, rightTotalH)
        out
    }

    val selectedSpec = remember(branches, selectedBranchId) {
        branches.firstOrNull { it.id == selectedBranchId }
    }
    val selectedBranchIndex = remember(branches, selectedBranchId) {
        branches.indexOfFirst { it.id == selectedBranchId }
    }

    // Gently pan viewport to bring an expanded branch and its leaves clearly into view
    fun focusOnBranch(branchId: String) {
        val pb = placedBranches.firstOrNull { it.spec.id == branchId } ?: return
        val targetX = if (pb.isLeft) pb.cx - 80f else pb.cx + 80f
        val dxPx = with(density) { (rootCx - targetX).dp.toPx() } * scale
        val dyPx = with(density) { (rootCy - pb.cy).dp.toPx() } * scale
        panOffset = Offset(dxPx.coerceIn(-1200f, 1200f), dyPx.coerceIn(-1600f, 1600f))
    }

    val canvasWidthPx = with(density) { treeWidthDp.dp.toPx() }
    val canvasHeightPx = with(density) { treeHeightDp.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewport = it }
            .background(SafarColors.Bg.copy(alpha = 0.35f))
            .pointerInput(rootTitle) {
                detectTransformGestures { _, pan, zoomDelta, _ ->
                    scale = (scale * zoomDelta).coerceIn(0.35f, 1.9f)
                    panOffset += pan
                }
            },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(treeWidthDp.dp, treeHeightDp.dp)
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = panOffset.x,
                    translationY = panOffset.y,
                ),
        ) {
            // Subtle dot grid + glowing organic Bezier tree branches
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dotStep = 42.dp.toPx()
                val dotColor = SafarColors.Ink.copy(alpha = 0.045f)
                var gx = dotStep / 2f
                while (gx < size.width) {
                    var gy = dotStep / 2f
                    while (gy < size.height) {
                        drawCircle(dotColor, radius = 1.6.dp.toPx(), center = Offset(gx, gy))
                        gy += dotStep
                    }
                    gx += dotStep
                }

                val rCxPx = rootCx.dp.toPx()
                val rCyPx = rootCy.dp.toPx()
                val rootHalfW = (rootW / 2f).dp.toPx()

                // Soft aura around central root
                drawCircle(
                    color = rootColor.copy(alpha = 0.14f),
                    radius = 148.dp.toPx(),
                    center = Offset(rCxPx, rCyPx),
                )

                for (pb in placedBranches) {
                    val isSel = pb.spec.id == selectedBranchId
                    val startX = if (pb.isLeft) rCxPx - rootHalfW else rCxPx + rootHalfW
                    val startY = rCyPx
                    val endX = pb.edgeToRootX.dp.toPx()
                    val endY = pb.cy.dp.toPx()
                    val midX = (startX + endX) / 2f

                    val path = Path().apply {
                        moveTo(startX, startY)
                        cubicTo(midX, startY, midX, endY, endX, endY)
                    }
                    if (isSel) {
                        drawPath(
                            path = path,
                            color = pb.spec.color.copy(alpha = 0.32f),
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                    drawPath(
                        path = path,
                        color = pb.spec.color.copy(alpha = if (selectedBranchId == null || isSel) 0.90f else 0.42f),
                        style = Stroke(width = (if (isSel) 4.2f else 3f).dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawCircle(pb.spec.color, radius = 4.8.dp.toPx(), center = Offset(startX, startY))
                    drawCircle(pb.spec.color, radius = 5.5.dp.toPx(), center = Offset(endX, endY))

                    // Draw secondary twig curves from branch node to each dynamic-height leaf
                    for (leaf in pb.leaves) {
                        val lxStart = leaf.parentEdgeX.dp.toPx()
                        val lyStart = leaf.parentEdgeY.dp.toPx()
                        val lxEnd = if (pb.isLeft) (leaf.cx + leafW / 2f).dp.toPx() else (leaf.cx - leafW / 2f).dp.toPx()
                        val lyEnd = leaf.cy.dp.toPx()
                        val lMidX = (lxStart + lxEnd) / 2f
                        val lPath = Path().apply {
                            moveTo(lxStart, lyStart)
                            cubicTo(lMidX, lyStart, lMidX, lyEnd, lxEnd, lyEnd)
                        }
                        val isLeafSel = selectedLeaf?.id == leaf.spec.id
                        drawPath(
                            path = lPath,
                            color = leaf.spec.color.copy(alpha = if (isLeafSel) 1f else 0.80f),
                            style = Stroke(width = (if (isLeafSel) 3.4f else 2.4f).dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawCircle(leaf.spec.color, radius = if (isLeafSel) 5.dp.toPx() else 3.8.dp.toPx(), center = Offset(lxEnd, lyEnd))
                    }
                }
            }

            // Central Root Trunk Node (auto-height, Devanagari-safe line height)
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = SafarColors.Card,
                border = BorderStroke(3.dp, rootColor),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            with(density) { (rootCx - rootW / 2f).dp.toPx() }.roundToInt(),
                            with(density) { (rootCy - rootH / 2f).dp.toPx() }.roundToInt(),
                        )
                    }
                    .size(rootW.dp, rootH.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .clickable {
                        selectedLeaf = null
                        onSelectBranch(null)
                    }
                    .testTag("tree_root_node"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = rootTitle,
                        color = SafarColors.Ink,
                        fontSize = 15.5.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    if (rootSubtitle.isNotBlank()) {
                        Text(
                            text = rootSubtitle,
                            color = rootColor,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Subject / Chapter Branch Nodes
            placedBranches.forEach { pb ->
                val isSel = pb.spec.id == selectedBranchId
                val alphaFactor = if (selectedBranchId == null || isSel) 1f else 0.80f
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (isSel) pb.spec.color else SafarColors.Card.copy(alpha = alphaFactor),
                    border = BorderStroke(if (isSel) 2.5.dp else 1.8.dp, if (isSel) SafarColors.Ink else pb.spec.color),
                    shadowElevation = if (isSel) 12.dp else 4.dp,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                with(density) { (pb.cx - nodeW / 2f).dp.toPx() }.roundToInt(),
                                with(density) { (pb.cy - pb.heightDp / 2f).dp.toPx() }.roundToInt(),
                            )
                        }
                        .size(nodeW.dp, pb.heightDp.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            selectedLeaf = null
                            if (isSel) {
                                onOpenBranch(pb.spec.id)
                            } else {
                                onSelectBranch(pb.spec.id)
                                focusOnBranch(pb.spec.id)
                            }
                        }
                        .testTag("tree_branch_${pb.spec.id}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (isSel) SafarColors.Ink else pb.spec.color),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = pb.spec.title,
                                color = SafarColors.Ink,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (pb.spec.meta.isNotBlank()) {
                                Text(
                                    text = pb.spec.meta,
                                    color = if (isSel) SafarColors.Ink.copy(alpha = 0.92f) else SafarColors.Muted,
                                    fontSize = 10.8.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = pb.spec.badge,
                            color = if (isSel) SafarColors.Ink else SafarColors.Gold,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }

                // Expanded Leaf Nodes (wide, dynamic height, full multi-line Devanagari/English wrapping!)
                pb.leaves.forEach { leaf ->
                    val isLeafSel = selectedLeaf?.id == leaf.spec.id
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isLeafSel) leaf.spec.color.copy(alpha = 0.28f) else SafarColors.Pill,
                        border = BorderStroke(
                            if (isLeafSel) 2.dp else 1.2.dp,
                            if (isLeafSel) SafarColors.Gold else leaf.spec.color.copy(alpha = 0.85f),
                        ),
                        shadowElevation = if (isLeafSel) 8.dp else 2.dp,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    with(density) { (leaf.cx - leafW / 2f).dp.toPx() }.roundToInt(),
                                    with(density) { (leaf.cy - leaf.heightDp / 2f).dp.toPx() }.roundToInt(),
                                )
                            }
                            .size(leafW.dp, leaf.heightDp.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                selectedLeaf = if (isLeafSel) null else leaf.spec
                            },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                        ) {
                            Text(
                                text = leaf.spec.label,
                                color = SafarColors.Gold,
                                fontSize = 11.8.sp,
                                lineHeight = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 4,
                                softWrap = true,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (leaf.spec.subLabel.isNotBlank()) {
                                Text(
                                    text = leaf.spec.subLabel,
                                    color = SafarColors.Ink.copy(alpha = 0.92f),
                                    fontSize = 10.8.sp,
                                    lineHeight = 15.5.sp,
                                    maxLines = 5,
                                    softWrap = true,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top subtle gesture tip
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = SafarColors.Card.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, SafarColors.Border),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
        ) {
            Text(
                text = "✋ स्वाइप / Pinch ज़ूम · शाखा पर टैप करें · पत्ते टैप = पूरा टेक्स्ट",
                color = SafarColors.Muted,
                fontSize = 10.8.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }

        // Floating Zoom Controls (right side above bottom bar)
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = SafarColors.Card.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, SafarColors.Border),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = if (selectedSpec != null || selectedLeaf != null) 186.dp else 92.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "−",
                    color = SafarColors.Ink,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { scale = (scale - 0.16f).coerceIn(0.35f, 1.9f) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
                Text(
                    text = "Fit",
                    color = SafarColors.Gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable {
                            val fitScale = if (viewport.width > 0 && canvasWidthPx > 0f) {
                                (viewport.width / canvasWidthPx * 0.98f).coerceIn(0.35f, 1.0f)
                            } else 0.62f
                            scale = fitScale
                            panOffset = Offset.Zero
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                )
                Text(
                    text = "+",
                    color = SafarColors.Ink,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { scale = (scale + 0.16f).coerceIn(0.35f, 1.9f) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // Bottom Context Card: Full Uncut Leaf Detail OR Selected Branch Action Bar + Prev/Next Branch Swipe Controls
        selectedSpec?.let { spec ->
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SafarColors.Card.copy(alpha = 0.97f),
                border = BorderStroke(1.5.dp, spec.color),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 14.dp, end = 14.dp, bottom = 78.dp)
                    .widthIn(max = 580.dp)
                    .fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Full uncut leaf text preview when user taps any expanded leaf
                    selectedLeaf?.let { leaf ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 140.dp)
                                .verticalScroll(rememberScrollState())
                                .background(leaf.color.copy(alpha = 0.14f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = leaf.label,
                                    color = SafarColors.Gold,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "✕",
                                    color = SafarColors.Muted,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { selectedLeaf = null }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            if (leaf.subLabel.isNotBlank()) {
                                Text(
                                    text = leaf.subLabel,
                                    color = SafarColors.Ink,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (branches.size > 1) {
                            Text(
                                text = "‹",
                                color = SafarColors.Gold,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable {
                                        val prevIdx = if (selectedBranchIndex <= 0) branches.lastIndex else selectedBranchIndex - 1
                                        val prevId = branches[prevIdx].id
                                        selectedLeaf = null
                                        onSelectBranch(prevId)
                                        focusOnBranch(prevId)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            if (actionBar != null) {
                                actionBar(spec)
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(modifier = Modifier.widthIn(max = 240.dp)) {
                                        Text(
                                            text = spec.title,
                                            color = SafarColors.Ink,
                                            fontSize = 14.sp,
                                            lineHeight = 19.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (spec.meta.isNotBlank()) {
                                            Text(
                                                text = spec.meta,
                                                color = SafarColors.Muted,
                                                fontSize = 11.5.sp,
                                                lineHeight = 16.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    SafarToolPill(
                                        label = "🌳 खोलें →",
                                        highlight = true,
                                        onClick = { onOpenBranch(spec.id) },
                                    )
                                }
                            }
                        }
                        if (branches.size > 1) {
                            Text(
                                text = "›",
                                color = SafarColors.Gold,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable {
                                        val nextIdx = if (selectedBranchIndex < 0 || selectedBranchIndex >= branches.lastIndex) 0 else selectedBranchIndex + 1
                                        val nextId = branches[nextIdx].id
                                        selectedLeaf = null
                                        onSelectBranch(nextId)
                                        focusOnBranch(nextId)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        if (canvasHeightPx < 0f) Box(Modifier.size(0.dp))
    }
}

