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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Interactive zoomable & pannable branching Tree Mind Map (root center -> curved Bezier
 * branches radiating left & right -> expandable twig leaf nodes).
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
    var scale by remember(rootTitle) { mutableFloatStateOf(0.88f) }
    var panOffset by remember(rootTitle) { mutableStateOf(Offset.Zero) }

    // Split branches symmetrically left and right around the central root trunk
    val leftBranches = remember(branches) { branches.filterIndexed { i, _ -> i % 2 == 0 } }
    val rightBranches = remember(branches) { branches.filterIndexed { i, _ -> i % 2 == 1 } }

    // Compute layout coordinates in DP on a roomy virtual tree canvas
    val nodeW = 196f
    val nodeH = 66f
    val leafW = 172f
    val leafH = 44f
    val rootW = 210f
    val rootH = 88f
    val hGap1 = 104f // root -> branch horizontal curve span
    val hGap2 = 72f  // branch -> leaf horizontal curve span
    val vPad = 48f

    fun branchBlockHeight(b: TreeBranchSpec): Float {
        if (b.id != selectedBranchId || b.leaves.isEmpty()) return nodeH + 22f
        val leafCount = b.leaves.size.coerceAtMost(8)
        return max(nodeH + 22f, leafCount * (leafH + 10f) + 18f)
    }

    val leftTotalH = leftBranches.sumOf { branchBlockHeight(it).toDouble() }.toFloat()
    val rightTotalH = rightBranches.sumOf { branchBlockHeight(it).toDouble() }.toFloat()
    val treeHeightDp = max(max(leftTotalH, rightTotalH) + vPad * 2f, 520f)
    val halfWidthDp = (rootW / 2f) + hGap1 + nodeW + hGap2 + leafW + 48f
    val treeWidthDp = halfWidthDp * 2f
    val rootCx = treeWidthDp / 2f
    val rootCy = treeHeightDp / 2f

    data class PlacedLeaf(val spec: TreeLeafSpec, val cx: Float, val cy: Float, val parentEdgeX: Float, val parentEdgeY: Float)
    data class PlacedBranch(
        val spec: TreeBranchSpec,
        val isLeft: Boolean,
        val cx: Float,
        val cy: Float,
        val edgeToRootX: Float,
        val edgeToLeafX: Float,
        val leaves: List<PlacedLeaf>,
    )

    val placedBranches = remember(branches, selectedBranchId, treeHeightDp, treeWidthDp) {
        val out = ArrayList<PlacedBranch>(branches.size)

        fun placeSide(list: List<TreeBranchSpec>, isLeft: Boolean, totalH: Float) {
            var cursorY = rootCy - totalH / 2f
            for (b in list) {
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
                    val shown = b.leaves.take(8)
                    val leavesTotalH = shown.size * (leafH + 10f) - 10f
                    var ly = cy - leavesTotalH / 2f + leafH / 2f
                    val lcx = if (isLeft) {
                        edgeToLeafX - hGap2 - leafW / 2f
                    } else {
                        edgeToLeafX + hGap2 + leafW / 2f
                    }
                    shown.forEach { leaf ->
                        placedLeaves.add(PlacedLeaf(leaf, lcx, ly, edgeToLeafX, cy))
                        ly += leafH + 10f
                    }
                }
                out.add(PlacedBranch(b, isLeft, cx, cy, edgeToRootX, edgeToLeafX, placedLeaves))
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewport = it }
            .background(SafarColors.Bg.copy(alpha = 0.35f))
            .pointerInput(rootTitle) {
                detectTransformGestures { _, pan, zoomDelta, _ ->
                    scale = (scale * zoomDelta).coerceIn(0.45f, 1.85f)
                    panOffset += pan
                }
            },
    ) {
        // Transformed virtual tree surface
        val canvasWidthPx = with(density) { treeWidthDp.dp.toPx() }
        val canvasHeightPx = with(density) { treeHeightDp.dp.toPx() }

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
                val dotStep = 40.dp.toPx()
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
                    radius = 128.dp.toPx(),
                    center = Offset(rCxPx, rCyPx),
                )

                // Draw primary branches: Root -> Subject/Chapter nodes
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
                    // Outer soft glow for selected branch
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
                    // Junction dot nodes
                    drawCircle(pb.spec.color, radius = 4.8.dp.toPx(), center = Offset(startX, startY))
                    drawCircle(pb.spec.color, radius = 5.5.dp.toPx(), center = Offset(endX, endY))

                    // Draw secondary twig branches: Branch -> Key=Value / Chapter Leaf nodes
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
                        drawPath(
                            path = lPath,
                            color = leaf.spec.color.copy(alpha = 0.80f),
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawCircle(leaf.spec.color, radius = 3.8.dp.toPx(), center = Offset(lxEnd, lyEnd))
                    }
                }
            }

            // Central Root Trunk Node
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
                    .clickable { onSelectBranch(null) }
                    .testTag("tree_root_node"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = rootTitle,
                        color = SafarColors.Ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = rootSubtitle,
                        color = rootColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Subject / Chapter Branch Nodes
            placedBranches.forEach { pb ->
                val isSel = pb.spec.id == selectedBranchId
                val alphaFactor = if (selectedBranchId == null || isSel) 1f else 0.78f
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSel) pb.spec.color else SafarColors.Card.copy(alpha = alphaFactor),
                    border = BorderStroke(if (isSel) 2.5.dp else 1.8.dp, if (isSel) SafarColors.Ink else pb.spec.color),
                    shadowElevation = if (isSel) 12.dp else 4.dp,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                with(density) { (pb.cx - nodeW / 2f).dp.toPx() }.roundToInt(),
                                with(density) { (pb.cy - nodeH / 2f).dp.toPx() }.roundToInt(),
                            )
                        }
                        .size(nodeW.dp, nodeH.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            if (isSel) onOpenBranch(pb.spec.id) else onSelectBranch(pb.spec.id)
                        }
                        .testTag("tree_branch_${pb.spec.id}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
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
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = pb.spec.title,
                                color = SafarColors.Ink,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = pb.spec.meta,
                                color = if (isSel) SafarColors.Ink.copy(alpha = 0.92f) else SafarColors.Muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = pb.spec.badge,
                            color = if (isSel) SafarColors.Ink else SafarColors.Gold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }

                // Twig Leaf Nodes (sprouting outward when branch is selected!)
                pb.leaves.forEach { leaf ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SafarColors.Pill,
                        border = BorderStroke(1.2.dp, leaf.spec.color.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    with(density) { (leaf.cx - leafW / 2f).dp.toPx() }.roundToInt(),
                                    with(density) { (leaf.cy - leafH / 2f).dp.toPx() }.roundToInt(),
                                )
                            }
                            .size(leafW.dp, leafH.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenBranch(pb.spec.id) },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = leaf.spec.label,
                                color = SafarColors.Gold,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (leaf.spec.subLabel.isNotBlank()) {
                                Text(
                                    text = leaf.spec.subLabel,
                                    color = SafarColors.Ink.copy(alpha = 0.88f),
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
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
            color = SafarColors.Card.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, SafarColors.Border),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
        ) {
            Text(
                text = "✋ खींचें / Pinch ज़ूम · नोड टैप करें = शाखाएँ खुलेंगी",
                color = SafarColors.Muted,
                fontSize = 11.sp,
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
                .padding(end = 14.dp, bottom = if (selectedSpec != null) 148.dp else 92.dp),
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
                        .clickable { scale = (scale - 0.16f).coerceIn(0.45f, 1.85f) }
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
                                (viewport.width / canvasWidthPx * 0.96f).coerceIn(0.45f, 1.05f)
                            } else 0.72f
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
                        .clickable { scale = (scale + 0.16f).coerceIn(0.45f, 1.85f) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // Bottom Context Action Bar for Selected Tree Node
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
                if (actionBar != null) {
                    actionBar(spec)
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.widthIn(max = 220.dp)) {
                            Text(
                                text = spec.title,
                                color = SafarColors.Ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = spec.meta,
                                color = SafarColors.Muted,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                            )
                        }
                        SafarToolPill(
                            label = "🌳 शाखाएँ खोलें →",
                            highlight = true,
                            onClick = { onOpenBranch(spec.id) },
                        )
                    }
                }
            }
        }

        // Keep canvasHeightPx lint-clean
        if (canvasHeightPx < 0f) Box(Modifier.size(0.dp))
    }
}
