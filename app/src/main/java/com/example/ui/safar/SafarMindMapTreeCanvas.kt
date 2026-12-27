package com.example.ui.safar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Data specs for the zoomable radial Mind Map Canvas (used for both Bank trees and AI trees).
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

private data class MeasuredNodeSize(val wDp: Float, val hDp: Float)

private data class PlacedLeaf(
    val spec: TreeLeafSpec,
    val cx: Float,
    val cy: Float,
    val wDp: Float,
    val hDp: Float,
    val parentEdgeX: Float,
    val parentEdgeY: Float,
)

private data class PlacedBranch(
    val spec: TreeBranchSpec,
    val isLeft: Boolean,
    val cx: Float,
    val cy: Float,
    val wDp: Float,
    val hDp: Float,
    val edgeToRootX: Float,
    val edgeToLeafX: Float,
    val leaves: List<PlacedLeaf>,
)

/**
 * Pixel-exact, Devanagari-safe interactive XMind-style Radial Mind Map Canvas.
 * Uses Compose's TextMeasurer so NO text node ever clips, guesses line count, or overlaps.
 */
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
    val textMeasurer = rememberTextMeasurer()

    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var targetScale by remember(rootTitle) { mutableFloatStateOf(0.88f) }
    var targetPan by remember(rootTitle) { mutableStateOf(Offset.Zero) }
    var isGesturing by remember { mutableStateOf(false) }
    var selectedLeaf by remember(rootTitle, selectedBranchId) { mutableStateOf<TreeLeafSpec?>(null) }

    val animScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (isGesturing) spring(stiffness = 10000f) else spring(stiffness = Spring.StiffnessMediumLow),
        label = "mindmap_canvas_scale",
    )
    val animPan by animateOffsetAsState(
        targetValue = targetPan,
        animationSpec = if (isGesturing) spring(stiffness = 10000f) else spring(stiffness = Spring.StiffnessMediumLow),
        label = "mindmap_canvas_pan",
    )

    // Pre-measure styles matching actual rendered Text composables exactly
    val rootTitleStyle = remember {
        TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    }
    val rootSubStyle = remember {
        TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
    val branchTitleStyle = remember {
        TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
    }
    val branchMetaStyle = remember {
        TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
    }
    val leafLabelStyle = remember {
        TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
    }
    val leafSubStyle = remember {
        TextStyle(fontSize = 11.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal)
    }

    val rootWDp = 246f
    val nodeWDp = 248f
    val leafWDp = 268f
    val hGap1 = 96f
    val hGap2 = 76f
    val vPad = 76f
    val leafGap = 14f
    val branchGap = 22f

    fun measureNode(
        primary: String,
        secondary: String,
        widthDp: Float,
        horizontalPadDp: Float,
        verticalPadDp: Float,
        gapDp: Float,
        minHDp: Float,
        pStyle: TextStyle,
        sStyle: TextStyle,
        pMaxLines: Int,
        sMaxLines: Int,
    ): MeasuredNodeSize {
        val innerPx = with(density) { (widthDp - horizontalPadDp).coerceAtLeast(60f).dp.roundToPx() }
        val pRes = textMeasurer.measure(
            text = primary,
            style = pStyle,
            maxLines = pMaxLines,
            overflow = TextOverflow.Ellipsis,
            constraints = Constraints(maxWidth = innerPx),
        )
        val pHDp = with(density) { pRes.size.height.toDp().value }
        val sHDp = if (secondary.isNotBlank()) {
            val sRes = textMeasurer.measure(
                text = secondary,
                style = sStyle,
                maxLines = sMaxLines,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = innerPx),
            )
            with(density) { sRes.size.height.toDp().value } + gapDp
        } else 0f
        return MeasuredNodeSize(widthDp, max(minHDp, pHDp + sHDp + verticalPadDp))
    }

    val rootSize = remember(rootTitle, rootSubtitle, density) {
        measureNode(
            primary = rootTitle,
            secondary = rootSubtitle,
            widthDp = rootWDp,
            horizontalPadDp = 36f,
            verticalPadDp = 34f,
            gapDp = 6f,
            minHDp = 104f,
            pStyle = rootTitleStyle,
            sStyle = rootSubStyle,
            pMaxLines = 3,
            sMaxLines = 3,
        )
    }

    val branchSizes = remember(branches, density) {
        branches.associate { b ->
            b.id to measureNode(
                primary = b.title,
                secondary = b.meta,
                widthDp = nodeWDp,
                horizontalPadDp = 78f, // color indicator + badge + padding
                verticalPadDp = 28f,
                gapDp = 4f,
                minHDp = 74f,
                pStyle = branchTitleStyle,
                sStyle = branchMetaStyle,
                pMaxLines = 4,
                sMaxLines = 3,
            )
        }
    }

    val leafSizes = remember(branches, selectedBranchId, density) {
        val sel = branches.firstOrNull { it.id == selectedBranchId }
        sel?.leaves?.take(12)?.associate { l ->
            l.id to measureNode(
                primary = l.label,
                secondary = l.subLabel,
                widthDp = leafWDp,
                horizontalPadDp = 28f,
                verticalPadDp = 24f,
                gapDp = 4f,
                minHDp = 54f,
                pStyle = leafLabelStyle,
                sStyle = leafSubStyle,
                pMaxLines = 5,
                sMaxLines = 6,
            )
        }.orEmpty()
    }

    // Split cleanly left & right so the tree looks balanced like a real organic mind map
    val leftBranches = remember(branches) { branches.filterIndexed { i, _ -> i % 2 == 0 } }
    val rightBranches = remember(branches) { branches.filterIndexed { i, _ -> i % 2 == 1 } }

    fun branchBlockH(b: TreeBranchSpec): Float {
        val own = (branchSizes[b.id]?.hDp ?: 80f) + branchGap
        if (b.id != selectedBranchId || b.leaves.isEmpty()) return own
        val shown = b.leaves.take(12)
        val leavesH = shown.sumOf { (leafSizes[it.id]?.hDp ?: 60f).toDouble() }.toFloat() +
            (shown.size - 1).coerceAtLeast(0) * leafGap + 28f
        return max(own, leavesH)
    }

    val leftTotalH = leftBranches.sumOf { branchBlockH(it).toDouble() }.toFloat()
    val rightTotalH = rightBranches.sumOf { branchBlockH(it).toDouble() }.toFloat()
    val treeHeightDp = max(max(leftTotalH, rightTotalH) + vPad * 2f, 540f)
    val halfWidthDp = (rootWDp / 2f) + hGap1 + nodeWDp + hGap2 + leafWDp + 68f
    val treeWidthDp = halfWidthDp * 2f
    val rootCx = treeWidthDp / 2f
    val rootCy = treeHeightDp / 2f

    val placedBranches = remember(branches, selectedBranchId, treeHeightDp, treeWidthDp, branchSizes, leafSizes) {
        val out = ArrayList<PlacedBranch>(branches.size)

        fun placeSide(list: List<TreeBranchSpec>, isLeft: Boolean, totalH: Float) {
            var cursorY = rootCy - totalH / 2f
            for (b in list) {
                val sz = branchSizes[b.id] ?: MeasuredNodeSize(nodeWDp, 80f)
                val blockH = branchBlockH(b)
                val cy = cursorY + blockH / 2f
                val cx = if (isLeft) {
                    rootCx - rootWDp / 2f - hGap1 - sz.wDp / 2f
                } else {
                    rootCx + rootWDp / 2f + hGap1 + sz.wDp / 2f
                }
                val edgeToRootX = if (isLeft) cx + sz.wDp / 2f else cx - sz.wDp / 2f
                val edgeToLeafX = if (isLeft) cx - sz.wDp / 2f else cx + sz.wDp / 2f

                val leaves = ArrayList<PlacedLeaf>()
                if (b.id == selectedBranchId && b.leaves.isNotEmpty()) {
                    val shown = b.leaves.take(12)
                    val heights = shown.map { leafSizes[it.id]?.hDp ?: 60f }
                    val leavesTotalH = heights.sum() + (shown.size - 1).coerceAtLeast(0) * leafGap
                    var lyTop = cy - leavesTotalH / 2f
                    val lcx = if (isLeft) {
                        edgeToLeafX - hGap2 - leafWDp / 2f
                    } else {
                        edgeToLeafX + hGap2 + leafWDp / 2f
                    }
                    shown.forEachIndexed { idx, leaf ->
                        val lh = heights[idx]
                        leaves.add(PlacedLeaf(leaf, lcx, lyTop + lh / 2f, leafWDp, lh, edgeToLeafX, cy))
                        lyTop += lh + leafGap
                    }
                }
                out.add(PlacedBranch(b, isLeft, cx, cy, sz.wDp, sz.hDp, edgeToRootX, edgeToLeafX, leaves))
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

    fun focusOnBranch(branchId: String) {
        val pb = placedBranches.firstOrNull { it.spec.id == branchId } ?: return
        isGesturing = false
        val targetScaleLocal = if (pb.leaves.isNotEmpty()) 0.78f else 0.90f
        targetScale = targetScaleLocal
        val targetX = if (pb.leaves.isNotEmpty()) {
            if (pb.isLeft) pb.cx - 120f else pb.cx + 120f
        } else {
            if (pb.isLeft) pb.cx - 25f else pb.cx + 25f
        }
        val dxPx = with(density) { (rootCx - targetX).dp.toPx() } * targetScaleLocal
        val dyPx = with(density) { (rootCy - pb.cy).dp.toPx() } * targetScaleLocal
        targetPan = Offset(dxPx, dyPx)
    }

    fun fitToRoot() {
        isGesturing = false
        targetScale = 0.86f
        targetPan = Offset.Zero
    }

    LaunchedEffect(rootTitle, selectedBranchId) {
        if (selectedBranchId != null) {
            focusOnBranch(selectedBranchId)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewport = it }
            .background(
                Brush.radialGradient(
                    colors = listOf(rootColor.copy(alpha = 0.14f), SafarColors.Bg, SafarColors.BgNavy),
                    radius = 1200f,
                )
            )
            .pointerInput(rootTitle) {
                detectTapGestures(
                    onDoubleTap = {
                        isGesturing = false
                        if (targetScale < 0.75f) {
                            targetScale = 0.96f
                            targetPan = Offset.Zero
                        } else {
                            fitToRoot()
                        }
                    },
                )
            }
            .pointerInput(rootTitle) {
                detectTransformGestures { _, pan, zoomDelta, _ ->
                    isGesturing = true
                    targetScale = (targetScale * zoomDelta).coerceIn(0.32f, 2.0f)
                    targetPan += pan
                }
            },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(treeWidthDp.dp, treeHeightDp.dp)
                .graphicsLayer(
                    scaleX = animScale,
                    scaleY = animScale,
                    translationX = animPan.x,
                    translationY = animPan.y,
                ),
        ) {
            // Subtle dot grid + organic glowing tapered Bezier branches
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dotStep = 40.dp.toPx()
                val dotColor = SafarColors.Ink.copy(alpha = 0.055f)
                var gx = dotStep / 2f
                while (gx < size.width) {
                    var gy = dotStep / 2f
                    while (gy < size.height) {
                        drawCircle(dotColor, radius = 1.4.dp.toPx(), center = Offset(gx, gy))
                        gy += dotStep
                    }
                    gx += dotStep
                }

                val rCxPx = rootCx.dp.toPx()
                val rCyPx = rootCy.dp.toPx()
                val rootHalfW = (rootWDp / 2f).dp.toPx()

                // Ambient halo behind central topic node
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(rootColor.copy(alpha = 0.30f), Color.Transparent),
                        center = Offset(rCxPx, rCyPx),
                        radius = 210.dp.toPx(),
                    ),
                    radius = 210.dp.toPx(),
                    center = Offset(rCxPx, rCyPx),
                )

                for (pb in placedBranches) {
                    val isSel = pb.spec.id == selectedBranchId
                    val hasSelection = selectedBranchId != null
                    val startX = if (pb.isLeft) rCxPx - rootHalfW else rCxPx + rootHalfW
                    val startY = rCyPx
                    val endX = pb.edgeToRootX.dp.toPx()
                    val endY = pb.cy.dp.toPx()
                    val ctrlOffset = (endX - startX) * 0.52f

                    val mainPath = Path().apply {
                        moveTo(startX, startY)
                        cubicTo(startX + ctrlOffset, startY, endX - ctrlOffset, endY, endX, endY)
                    }

                    val lineAlpha = when {
                        isSel -> 1f
                        hasSelection -> 0.25f
                        else -> 0.78f
                    }

                    if (isSel) {
                        drawPath(
                            path = mainPath,
                            color = pb.spec.color.copy(alpha = 0.28f),
                            style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                    drawPath(
                        path = mainPath,
                        color = pb.spec.color.copy(alpha = lineAlpha),
                        style = Stroke(
                            width = (if (isSel) 4.4f else 2.6f).dp.toPx(),
                            cap = StrokeCap.Round,
                        ),
                    )
                    // Junction dots
                    drawCircle(
                        color = pb.spec.color.copy(alpha = lineAlpha),
                        radius = (if (isSel) 5.5f else 4f).dp.toPx(),
                        center = Offset(startX, startY),
                    )
                    drawCircle(
                        color = if (isSel) SafarColors.Ink else pb.spec.color.copy(alpha = lineAlpha),
                        radius = (if (isSel) 6f else 4.2f).dp.toPx(),
                        center = Offset(endX, endY),
                    )

                    // Leaf twigs
                    for (leaf in pb.leaves) {
                        val lxStart = leaf.parentEdgeX.dp.toPx()
                        val lyStart = leaf.parentEdgeY.dp.toPx()
                        val lxEnd = if (pb.isLeft) (leaf.cx + leaf.wDp / 2f).dp.toPx() else (leaf.cx - leaf.wDp / 2f).dp.toPx()
                        val lyEnd = leaf.cy.dp.toPx()
                        val lCtrl = (lxEnd - lxStart) * 0.50f
                        val lPath = Path().apply {
                            moveTo(lxStart, lyStart)
                            cubicTo(lxStart + lCtrl, lyStart, lxEnd - lCtrl, lyEnd, lxEnd, lyEnd)
                        }
                        val isLeafSel = selectedLeaf?.id == leaf.spec.id
                        if (isLeafSel) {
                            drawPath(
                                path = lPath,
                                color = SafarColors.Gold.copy(alpha = 0.35f),
                                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                        drawPath(
                            path = lPath,
                            color = if (isLeafSel) SafarColors.Gold else leaf.spec.color.copy(alpha = 0.85f),
                            style = Stroke(width = (if (isLeafSel) 3.4f else 2.2f).dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawCircle(
                            color = if (isLeafSel) SafarColors.Gold else leaf.spec.color,
                            radius = (if (isLeafSel) 4.8f else 3.5f).dp.toPx(),
                            center = Offset(lxEnd, lyEnd),
                        )
                    }
                }
            }

            // Central Root Node
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = SafarColors.Card,
                border = BorderStroke(2.5.dp, rootColor),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            with(density) { (rootCx - rootSize.wDp / 2f).dp.toPx() }.roundToInt(),
                            with(density) { (rootCy - rootSize.hDp / 2f).dp.toPx() }.roundToInt(),
                        )
                    }
                    .size(rootSize.wDp.dp, rootSize.hDp.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .clickable {
                        selectedLeaf = null
                        onSelectBranch(null)
                        fitToRoot()
                    }
                    .testTag("tree_root_node"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(rootColor.copy(alpha = 0.22f), SafarColors.Card)
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = rootTitle,
                        color = SafarColors.Ink,
                        style = rootTitleStyle,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (rootSubtitle.isNotBlank()) {
                        Text(
                            text = rootSubtitle,
                            color = rootColor,
                            style = rootSubStyle,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Branch Nodes
            placedBranches.forEach { pb ->
                val isSel = pb.spec.id == selectedBranchId
                val hasSelection = selectedBranchId != null
                val cardAlpha = if (!hasSelection || isSel) 1f else 0.62f

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (isSel) pb.spec.color else SafarColors.Card.copy(alpha = cardAlpha),
                    border = BorderStroke(
                        width = if (isSel) 2.dp else 1.5.dp,
                        color = if (isSel) SafarColors.Ink else pb.spec.color.copy(alpha = if (hasSelection) 0.45f else 0.85f),
                    ),
                    shadowElevation = if (isSel) 14.dp else 4.dp,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                with(density) { (pb.cx - pb.wDp / 2f).dp.toPx() }.roundToInt(),
                                with(density) { (pb.cy - pb.hDp / 2f).dp.toPx() }.roundToInt(),
                            )
                        }
                        .size(pb.wDp.dp, pb.hDp.dp)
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
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (isSel) SafarColors.Ink else pb.spec.color),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = pb.spec.title,
                                color = SafarColors.Ink,
                                style = branchTitleStyle,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (pb.spec.meta.isNotBlank()) {
                                Text(
                                    text = pb.spec.meta,
                                    color = if (isSel) SafarColors.Ink.copy(alpha = 0.92f) else SafarColors.Muted,
                                    style = branchMetaStyle,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = pb.spec.badge,
                            color = if (isSel) SafarColors.Ink else SafarColors.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }

                // Expanded Leaf Nodes (exact TextMeasurer height!)
                pb.leaves.forEach { leaf ->
                    val isLeafSel = selectedLeaf?.id == leaf.spec.id
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isLeafSel) leaf.spec.color.copy(alpha = 0.28f) else SafarColors.Card.copy(alpha = 0.96f),
                        border = BorderStroke(
                            width = if (isLeafSel) 2.dp else 1.2.dp,
                            color = if (isLeafSel) SafarColors.Gold else leaf.spec.color.copy(alpha = 0.72f),
                        ),
                        shadowElevation = if (isLeafSel) 10.dp else 3.dp,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    with(density) { (leaf.cx - leaf.wDp / 2f).dp.toPx() }.roundToInt(),
                                    with(density) { (leaf.cy - leaf.hDp / 2f).dp.toPx() }.roundToInt(),
                                )
                            }
                            .size(leaf.wDp.dp, leaf.hDp.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedLeaf = if (isLeafSel) null else leaf.spec },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                        ) {
                            Text(
                                text = leaf.spec.label,
                                color = SafarColors.Gold,
                                style = leafLabelStyle,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (leaf.spec.subLabel.isNotBlank()) {
                                Text(
                                    text = leaf.spec.subLabel,
                                    color = SafarColors.Ink.copy(alpha = 0.92f),
                                    style = leafSubStyle,
                                    maxLines = 6,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact floating zoom controls (top-right, out of bottom sheet's way)
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = SafarColors.Card.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, SafarColors.Border),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable {
                            isGesturing = false
                            targetScale = (targetScale - 0.16f).coerceIn(0.32f, 2.0f)
                        },
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "ज़ूम आउट", tint = SafarColors.Ink, modifier = Modifier.size(18.dp))
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable {
                            isGesturing = false
                            val canvasWPx = with(density) { treeWidthDp.dp.toPx() }
                            val fit = if (viewport.width > 0 && canvasWPx > 0f) {
                                (viewport.width / canvasWPx * 0.98f).coerceIn(0.34f, 0.95f)
                            } else 0.56f
                            targetScale = fit
                            targetPan = Offset.Zero
                        },
                ) {
                    Icon(Icons.Rounded.FitScreen, contentDescription = "फिट स्क्रीन", tint = SafarColors.Gold, modifier = Modifier.size(18.dp))
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable {
                            isGesturing = false
                            targetScale = (targetScale + 0.16f).coerceIn(0.32f, 2.0f)
                        },
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "ज़ूम इन", tint = SafarColors.Ink, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Subtle helper hint when nothing is selected
        AnimatedVisibility(
            visible = selectedSpec == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = SafarColors.Card.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, SafarColors.Border),
            ) {
                Text(
                    text = "शाखा टैप करें = पत्तियाँ खोलें · Double-tap = ज़ूम",
                    color = SafarColors.Muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }

        // Crisp bottom inspection & action sheet when a branch is selected
        AnimatedVisibility(
            visible = selectedSpec != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                .widthIn(max = 580.dp)
                .fillMaxWidth(),
        ) {
            selectedSpec?.let { spec ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card.copy(alpha = 0.98f),
                    border = BorderStroke(1.5.dp, spec.color.copy(alpha = 0.85f)),
                    shadowElevation = 14.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Optional full uncut leaf detail header
                        selectedLeaf?.let { leaf ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 160.dp)
                                    .verticalScroll(rememberScrollState())
                                    .background(leaf.color.copy(alpha = 0.16f))
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = leaf.label,
                                        color = SafarColors.Gold,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .clickable { selectedLeaf = null },
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "बंद करें",
                                            tint = SafarColors.Muted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                if (leaf.subLabel.isNotBlank()) {
                                    Text(
                                        text = leaf.subLabel,
                                        color = SafarColors.Ink,
                                        fontSize = 13.5.sp,
                                        lineHeight = 20.sp,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (branches.size > 1) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable {
                                            val prevIdx = if (selectedBranchIndex <= 0) branches.lastIndex else selectedBranchIndex - 1
                                            selectedLeaf = null
                                            onSelectBranch(branches[prevIdx].id)
                                        },
                                ) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "पिछली शाखा", tint = SafarColors.Gold, modifier = Modifier.size(26.dp))
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                if (actionBar != null) {
                                    actionBar(spec)
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 6.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(modifier = Modifier.widthIn(max = 220.dp)) {
                                            Text(
                                                text = spec.title,
                                                color = SafarColors.Ink,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (spec.meta.isNotBlank()) {
                                                Text(
                                                    text = spec.meta,
                                                    color = SafarColors.Muted,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        SafarToolPill(
                                            label = "खोलें →",
                                            highlight = true,
                                            onClick = { onOpenBranch(spec.id) },
                                        )
                                    }
                                }
                            }
                            if (branches.size > 1) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable {
                                            val nextIdx = if (selectedBranchIndex < 0 || selectedBranchIndex >= branches.lastIndex) 0 else selectedBranchIndex + 1
                                            selectedLeaf = null
                                            onSelectBranch(branches[nextIdx].id)
                                        },
                                ) {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "अगली शाखा", tint = SafarColors.Gold, modifier = Modifier.size(26.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
