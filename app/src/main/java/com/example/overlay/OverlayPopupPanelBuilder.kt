package com.example.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.model.EraserMode
import com.example.model.LaserMode
import com.example.model.LinePattern
import com.example.model.OverlayPaperStyle
import com.example.model.PenStyle
import com.example.model.SavedPenPreset
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarSize

internal class OverlayPopupPanelBuilder(
    private val context: Context,
    private val isDark: Boolean,
) {
    private val bgColor = if (isDark) 0xF511212E.toInt() else 0xF8FFFFFF.toInt()
    private val cardColor = if (isDark) 0xFF1A2F40.toInt() else 0xFFEBF4FB.toInt()
    private val textPrimary = if (isDark) 0xFFF1F7FB.toInt() else 0xFF0F2433.toInt()
    private val accentTeal = 0xFF0B6E7A.toInt()
    private val borderStroke = if (isDark) 0x6634D399 else 0x550B6E7A

    fun createPanelContainer(title: String, onClose: () -> Unit): LinearLayout {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), borderStroke)
            }
            elevation = dp(12).toFloat()
        }
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(context).apply {
            text = title
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(chip("✕", selected = false, onClick = onClose))
        root.addView(header)
        return root
    }

    fun sectionLabel(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(if (isDark) 0xFF9FB8C9.toInt() else 0xFF476275.toInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, dp(8), 0, dp(4))
    }

    fun chipRow(): Pair<HorizontalScrollView, LinearLayout> {
        val scroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        scroll.addView(row)
        return scroll to row
    }

    fun chip(
        label: String,
        selected: Boolean,
        proLocked: Boolean = false,
        onClick: () -> Unit,
    ): TextView {
        val display = if (proLocked) "🔒 $label" else label
        return TextView(context).apply {
            text = display
            setTextColor(if (selected) Color.WHITE else textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(11), dp(7), dp(11), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply {
                setColor(if (selected) accentTeal else cardColor)
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener { onClick() }
        }
    }

    fun colorSwatch(colorArgb: Int, selected: Boolean, onClick: () -> Unit): View {
        return View(context).apply {
            val size = dp(28)
            layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(colorArgb)
                setStroke(dp(if (selected) 3 else 1), if (selected) accentTeal else 0x44000000)
            }
            setOnClickListener { onClick() }
        }
    }

    fun buildPenPopup(
        isPremium: Boolean,
        activeStyle: PenStyle,
        activePattern: LinePattern,
        activeWidthDp: Float,
        activeColor: Int,
        palette: IntArray,
        myPens: List<SavedPenPreset>,
        onSelectStyle: (PenStyle) -> Unit,
        onSelectPattern: (LinePattern) -> Unit,
        onSelectWidth: (Float) -> Unit,
        onSelectColor: (Int) -> Unit,
        onApplyPreset: (SavedPenPreset) -> Unit,
        onSaveCurrentToMyPens: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val root = createPanelContainer("Pen Studio", onClose)

        root.addView(sectionLabel("Pen Style"))
        val (styleScroll, styleRow) = chipRow()
        PenStyle.entries.forEach { st ->
            val locked = st.isPremium && !isPremium
            styleRow.addView(chip(st.name.lowercase().replaceFirstChar { it.uppercase() }, activeStyle == st, locked) {
                onSelectStyle(st)
            })
        }
        root.addView(styleScroll)

        root.addView(sectionLabel("Line Pattern"))
        val (patScroll, patRow) = chipRow()
        LinePattern.entries.forEach { pat ->
            patRow.addView(chip(pat.name.lowercase().replaceFirstChar { it.uppercase() }, activePattern == pat) {
                onSelectPattern(pat)
            })
        }
        root.addView(patScroll)

        root.addView(sectionLabel("Thickness"))
        val (wScroll, wRow) = chipRow()
        listOf(3f to "Fine", 6f to "Medium", 11f to "Bold", 17f to "Marker").forEach { (w, lbl) ->
            wRow.addView(chip(lbl, kotlin.math.abs(activeWidthDp - w) < 1.5f) { onSelectWidth(w) })
        }
        root.addView(wScroll)

        root.addView(sectionLabel("Color"))
        val (cScroll, cRow) = chipRow()
        palette.forEach { c ->
            cRow.addView(colorSwatch(c, c == activeColor) { onSelectColor(c) })
        }
        root.addView(cScroll)

        root.addView(sectionLabel("My Pens"))
        val (mpScroll, mpRow) = chipRow()
        mpRow.addView(chip("+ Save Pen", selected = false) { onSaveCurrentToMyPens() })
        myPens.forEach { preset ->
            mpRow.addView(chip(preset.name, selected = preset.colorArgb == activeColor && preset.penStyle == activeStyle) {
                onApplyPreset(preset)
            })
        }
        root.addView(mpScroll)
        return root
    }

    fun buildHighlighterPopup(
        activeOpacity: Float,
        activeWidthDp: Float,
        activeColor: Int,
        palette: IntArray,
        onOpacity: (Float) -> Unit,
        onWidth: (Float) -> Unit,
        onColor: (Int) -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val root = createPanelContainer("Highlighter", onClose)
        root.addView(sectionLabel("Opacity"))
        val (oScroll, oRow) = chipRow()
        listOf(0.25f to "25%", 0.38f to "38%", 0.55f to "55%", 0.72f to "72%").forEach { (op, lbl) ->
            oRow.addView(chip(lbl, kotlin.math.abs(activeOpacity - op) < 0.08f) { onOpacity(op) })
        }
        root.addView(oScroll)

        root.addView(sectionLabel("Tip Size"))
        val (wScroll, wRow) = chipRow()
        listOf(6f to "Narrow", 11f to "Wide", 17f to "Broad").forEach { (w, lbl) ->
            wRow.addView(chip(lbl, kotlin.math.abs(activeWidthDp - w) < 1.5f) { onWidth(w) })
        }
        root.addView(wScroll)

        root.addView(sectionLabel("Tint"))
        val (cScroll, cRow) = chipRow()
        palette.forEach { c ->
            cRow.addView(colorSwatch(c, c == activeColor) { onColor(c) })
        }
        root.addView(cScroll)
        return root
    }

    fun buildPaperPopup(
        isPremium: Boolean,
        activePaper: OverlayPaperStyle,
        rulerVisible: Boolean,
        onSelectPaper: (OverlayPaperStyle) -> Unit,
        onToggleRuler: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val root = createPanelContainer("Paper & Ruler", onClose)
        root.addView(sectionLabel("Background Sheet"))
        val (pScroll, pRow) = chipRow()
        OverlayPaperStyle.entries.forEach { paper ->
            val locked = paper.isPremium && !isPremium
            val label = paper.name.lowercase().replace("_", " ").replaceFirstChar { it.uppercase() }
            pRow.addView(chip(label, activePaper == paper, locked) { onSelectPaper(paper) })
        }
        root.addView(pScroll)

        root.addView(sectionLabel("Geometry Aid"))
        val (rScroll, rRow) = chipRow()
        rRow.addView(
            chip(
                if (rulerVisible) "Hide Ruler" else "Show Ruler",
                selected = rulerVisible,
                proLocked = !isPremium
            ) { onToggleRuler() }
        )
        root.addView(rScroll)
        return root
    }

    fun buildEraserPopup(
        activeMode: EraserMode,
        onSelectMode: (EraserMode) -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val root = createPanelContainer("Eraser Mode", onClose)
        val (eScroll, eRow) = chipRow()
        eRow.addView(chip("Pixel", activeMode == EraserMode.PIXEL) { onSelectMode(EraserMode.PIXEL) })
        eRow.addView(chip("Stroke", activeMode == EraserMode.STROKE) { onSelectMode(EraserMode.STROKE) })
        eRow.addView(chip("Clear All", false) { onSelectMode(EraserMode.CLEAR_ALL) })
        root.addView(eScroll)
        return root
    }

    fun buildMorePopup(
        isPremium: Boolean,
        activeTool: OverlayTool,
        laserMode: LaserMode,
        angleSnap15: Boolean,
        toolbarSize: ToolbarSize,
        dockEdge: ToolbarDockEdge,
        onSelectTool: (OverlayTool) -> Unit,
        onSelectLaser: (LaserMode) -> Unit,
        onSelectSticker: (String) -> Unit,
        onToggleSnap15: () -> Unit,
        onRedo: () -> Unit,
        onScreenshotHide: () -> Unit,
        onOpenTimer: () -> Unit,
        onSavePng: () -> Unit,
        onCycleBarSize: () -> Unit,
        onCycleDockEdge: () -> Unit,
        onStopOverlay: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val root = createPanelContainer("More Tools & Actions", onClose)

        root.addView(sectionLabel("Shapes & Smart Tools"))
        val (sScroll, sRow) = chipRow()
        listOf(
            OverlayTool.ARROW to "Arrow",
            OverlayTool.LINE to "Line",
            OverlayTool.RECT to "Rect",
            OverlayTool.CIRCLE to "Circle",
            OverlayTool.TEXT to "Text",
            OverlayTool.LASSO to "Lasso",
        ).forEach { (tool, lbl) ->
            sRow.addView(chip(lbl, activeTool == tool) { onSelectTool(tool) })
        }
        sRow.addView(chip(if (angleSnap15) "15° Snap: ON" else "15° Snap: OFF", angleSnap15) { onToggleSnap15() })
        root.addView(sScroll)

        root.addView(sectionLabel("Laser & Stickers"))
        val (lScroll, lRow) = chipRow()
        lRow.addView(chip("Laser 1-Color", activeTool == OverlayTool.LASER && laserMode == LaserMode.SINGLE_COLOR) {
            onSelectLaser(LaserMode.SINGLE_COLOR)
        })
        lRow.addView(chip("Rainbow Laser", activeTool == OverlayTool.LASER && laserMode == LaserMode.RAINBOW) {
            onSelectLaser(LaserMode.RAINBOW)
        })
        listOf("⭐", "💡", "✅", "❤️", "🎯", "🔥", "📌", "👏").forEach { glyph ->
            lRow.addView(chip(glyph, false) { onSelectSticker(glyph) })
        }
        root.addView(lScroll)

        root.addView(sectionLabel("Overlay & Capture"))
        val (aScroll, aRow) = chipRow()
        aRow.addView(chip("Redo", false) { onRedo() })
        aRow.addView(chip("📸 Hide 3.5s", false) { onScreenshotHide() })
        aRow.addView(chip("⏱ Timer", false, proLocked = !isPremium) { onOpenTimer() })
        aRow.addView(chip("💾 Save PNG", false) { onSavePng() })
        aRow.addView(chip("Size: ${toolbarSize.name.first()}", false) { onCycleBarSize() })
        aRow.addView(chip("Dock: ${dockEdge.name}", false) { onCycleDockEdge() })
        aRow.addView(chip("Close", false) { onStopOverlay() })
        root.addView(aScroll)

        return root
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }
}
