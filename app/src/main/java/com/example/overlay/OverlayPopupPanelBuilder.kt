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
import com.example.model.HandwritingLanguageOption
import com.example.model.LaserMode
import com.example.model.LinePattern
import com.example.model.OverlayPaperStyle
import com.example.model.PenStyle
import com.example.model.SavedColorPalette
import com.example.model.SavedPenPreset
import com.example.model.StylusQuickMenuAction
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarSize
import com.example.model.overlayPaperColorOptions
import kotlin.math.roundToInt

internal class OverlayPopupPanelBuilder(
    private val context: Context,
    private val isDark: Boolean,
    private val panelOpacity: Float = 0.86f,
) {
    private val alphaByte = (panelOpacity.coerceIn(0.45f, 0.98f) * 255f).roundToInt()
    private val bgColor = if (isDark) {
        Color.argb(alphaByte, 15, 31, 44)
    } else {
        Color.argb(alphaByte, 248, 252, 255)
    }
    private val cardColor = if (isDark) 0xCC1E3548.toInt() else 0xDDE5F1FA.toInt()
    private val textPrimary = if (isDark) 0xFFF1F7FB.toInt() else 0xFF0F2433.toInt()
    private val accentTeal = 0xFF0B6E7A.toInt()
    private val borderStroke = if (isDark) 0x7734D399 else 0x660B6E7A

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
        savedPalettes: List<SavedColorPalette>,
        myPens: List<SavedPenPreset>,
        autoCorrectEnabled: Boolean,
        onToggleAutoCorrect: () -> Unit,
        onSelectStyle: (PenStyle) -> Unit,
        onSelectPattern: (LinePattern) -> Unit,
        onSelectWidth: (Float) -> Unit,
        onSelectColor: (Int) -> Unit,
        onRefreshPalette: () -> Unit,
        onSavePalette: () -> Unit,
        onApplySavedPalette: (SavedColorPalette) -> Unit,
        onApplyPreset: (SavedPenPreset) -> Unit,
        onSaveCurrentToMyPens: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val root = createPanelContainer("Pen Studio", onClose)

        root.addView(sectionLabel("Pen Style & Smart Ink"))
        val (styleScroll, styleRow) = chipRow()
        PenStyle.entries.forEach { st ->
            val locked = st.isPremium && !isPremium
            styleRow.addView(chip(st.name.lowercase().replaceFirstChar { it.uppercase() }, activeStyle == st, locked) {
                onSelectStyle(st)
            })
        }
        styleRow.addView(chip("✍ AutoTxt", autoCorrectEnabled) { onToggleAutoCorrect() })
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

        root.addView(sectionLabel("Color & Palettes (${savedPalettes.size}/${if (isPremium) 25 else 3})"))
        val (cScroll, cRow) = chipRow()
        palette.forEach { c ->
            cRow.addView(colorSwatch(c, c == activeColor) { onSelectColor(c) })
        }
        cRow.addView(chip("🎲 Refresh", false) { onRefreshPalette() })
        cRow.addView(chip("+ Save Pal", false) { onSavePalette() })
        root.addView(cScroll)

        if (savedPalettes.isNotEmpty()) {
            val (spScroll, spRow) = chipRow()
            savedPalettes.forEach { sp ->
                spRow.addView(chip(sp.name, sp.colorsArgb.contains(activeColor)) { onApplySavedPalette(sp) })
            }
            root.addView(spScroll)
        }

        root.addView(sectionLabel("My Pens (${myPens.size}/${if (isPremium) 30 else 5})"))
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

    fun buildAutoCorrectPopup(
        autoCorrectEnabled: Boolean,
        selectedLangTag: String,
        onToggleAutoCorrect: () -> Unit,
        onSelectLanguageTag: (String) -> Unit,
        onConvertRecentInkNow: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val root = createPanelContainer("Any-Language Handwriting Auto-Correct", onClose)

        val (toggleScroll, toggleRow) = chipRow()
        toggleRow.addView(chip(if (autoCorrectEnabled) "Auto-Correct Pen: ON" else "Auto-Correct Pen: OFF", autoCorrectEnabled) {
            onToggleAutoCorrect()
        })
        toggleRow.addView(chip("✍ Convert Recent Ink", false) {
            onConvertRecentInkNow()
        })
        root.addView(toggleScroll)

        root.addView(sectionLabel("Handwriting Language (ML Kit + Offline Spellcheck)"))
        val (langScroll, langRow) = chipRow()
        HandwritingLanguageOption.entries.forEach { opt ->
            langRow.addView(chip(opt.displayLabel, selectedLangTag == opt.tag) {
                onSelectLanguageTag(opt.tag)
            })
        }
        root.addView(langScroll)
        return root
    }

    fun buildShortcutRingPopup(
        isPremium: Boolean,
        activeTool: OverlayTool,
        activeColor: Int,
        autoCorrectEnabled: Boolean,
        myPens: List<SavedPenPreset>,
        customActions: List<StylusQuickMenuAction>,
        quickColors: List<Int>,
        isCustomizing: Boolean = false,
        onExecuteAction: (StylusQuickMenuAction) -> Unit,
        onSelectColor: (Int) -> Unit,
        onToggleCustomAction: (StylusQuickMenuAction) -> Unit,
        onResetCustomMenu: () -> Unit,
        onToggleCustomizeMode: () -> Unit,
        onToggleAutoCorrect: () -> Unit,
        onApplyPreset: (SavedPenPreset) -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val root = createPanelContainer(
            if (isCustomizing) "Customize Stylus Menu" else "Stylus Quick Menu",
            onClose
        )

        root.addView(sectionLabel("Your Quick Tools (${customActions.size}/8)"))
        customActions.chunked(4).forEach { chunk ->
            val (scroll, row) = chipRow()
            chunk.forEach { act ->
                val isSelected = when (act) {
                    StylusQuickMenuAction.PEN -> activeTool == OverlayTool.PEN
                    StylusQuickMenuAction.HIGHLIGHTER -> activeTool == OverlayTool.HIGHLIGHTER
                    StylusQuickMenuAction.ERASER -> activeTool == OverlayTool.ERASER
                    StylusQuickMenuAction.LASSO -> activeTool == OverlayTool.LASSO
                    StylusQuickMenuAction.LASER -> activeTool == OverlayTool.LASER
                    StylusQuickMenuAction.LINE -> activeTool == OverlayTool.LINE
                    StylusQuickMenuAction.ARROW -> activeTool == OverlayTool.ARROW
                    StylusQuickMenuAction.RECTANGLE -> activeTool == OverlayTool.RECT
                    StylusQuickMenuAction.CIRCLE -> activeTool == OverlayTool.CIRCLE
                    StylusQuickMenuAction.TEXT -> activeTool == OverlayTool.TEXT
                    StylusQuickMenuAction.STICKER -> activeTool == OverlayTool.STICKER
                    StylusQuickMenuAction.PAN -> activeTool == OverlayTool.HAND
                    StylusQuickMenuAction.AUTO_CORRECT -> autoCorrectEnabled
                    else -> false
                }
                row.addView(chip("${act.glyph} ${act.shortLabel}", isSelected) { onExecuteAction(act) })
            }
            root.addView(scroll)
        }

        root.addView(sectionLabel("Quick Colors & Edit"))
        val (cScroll, cRow) = chipRow()
        quickColors.forEach { argb ->
            cRow.addView(colorSwatch(argb, argb == activeColor) { onSelectColor(argb) })
        }
        cRow.addView(chip(if (isCustomizing) "✓ Done" else "⚙ Edit", isCustomizing) { onToggleCustomizeMode() })
        root.addView(cScroll)

        if (isCustomizing) {
            root.addView(sectionLabel("Tap Actions to Add / Remove (3–8)"))
            StylusQuickMenuAction.entries.chunked(4).forEach { chunk ->
                val (scroll, row) = chipRow()
                chunk.forEach { act ->
                    row.addView(chip("${act.glyph} ${act.shortLabel}", act in customActions) {
                        onToggleCustomAction(act)
                    })
                }
                root.addView(scroll)
            }
            val (rScroll, rRow) = chipRow()
            rRow.addView(chip("↺ Reset Default", false) { onResetCustomMenu() })
            root.addView(rScroll)
        } else if (myPens.isNotEmpty()) {
            root.addView(sectionLabel("Saved Pens"))
            val (r2Scroll, r2Row) = chipRow()
            r2Row.addView(chip("✍ AutoTxt", autoCorrectEnabled) { onToggleAutoCorrect() })
            myPens.take(6).forEach { p ->
                r2Row.addView(chip("• ${p.name}", false) { onApplyPreset(p) })
            }
            if (!isPremium) {
                r2Row.addView(chip("30 Pens in Pro", false, proLocked = true) { onClose() })
            }
            root.addView(r2Scroll)
        }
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
        activePaperColorArgb: Int,
        activePaperOpacity: Float,
        rulerVisible: Boolean,
        onSelectPaper: (OverlayPaperStyle) -> Unit,
        onSelectPaperColor: (Int) -> Unit,
        onSelectPaperOpacity: (Float) -> Unit,
        onToggleRuler: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val root = createPanelContainer("Paper, Color & Ruler", onClose)
        root.addView(sectionLabel("Background Sheet"))
        val (pScroll, pRow) = chipRow()
        OverlayPaperStyle.entries.forEach { paper ->
            val locked = paper.isPremium && !isPremium
            val label = paper.name.lowercase().replace("_", " ").replaceFirstChar { it.uppercase() }
            pRow.addView(chip(label, activePaper == paper, locked) { onSelectPaper(paper) })
        }
        root.addView(pScroll)

        root.addView(sectionLabel("Paper Color (Auto-switches from Transparent)"))
        val (cScroll, cRow) = chipRow()
        overlayPaperColorOptions.forEach { (_, argb) ->
            cRow.addView(colorSwatch(argb, activePaperColorArgb == argb) { onSelectPaperColor(argb) })
        }
        root.addView(cScroll)

        root.addView(sectionLabel("Paper Opacity"))
        val (opScroll, opRow) = chipRow()
        listOf(0.65f to "65%", 0.85f to "85%", 0.92f to "92%", 1.0f to "Solid").forEach { (op, lbl) ->
            opRow.addView(chip(lbl, kotlin.math.abs(activePaperOpacity - op) < 0.06f) { onSelectPaperOpacity(op) })
        }
        root.addView(opScroll)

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

    fun buildCapturePopup(
        captureCount: Int,
        onCaptureScreen: () -> Unit,
        onCapturePaper: () -> Unit,
        onHideBarForScreenshot: () -> Unit,
        onOpenPaperColors: () -> Unit,
        onOpenCaptureVault: () -> Unit,
        onSaveToPhotos: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val root = createPanelContainer("Capture Screen, Paper & PDF", onClose)

        root.addView(sectionLabel("Save Directly Inside App Vault"))
        val (capScroll, capRow) = chipRow()
        capRow.addView(chip("📱 Screen Shot", true) { onCaptureScreen() })
        capRow.addView(chip("📄 Paper Shot", true) { onCapturePaper() })
        root.addView(capScroll)

        root.addView(sectionLabel("Stored Captures ($captureCount)"))
        val (vaultScroll, vaultRow) = chipRow()
        vaultRow.addView(chip("🗂 Open Vault / Make PDF ($captureCount)", false) { onOpenCaptureVault() })
        vaultRow.addView(chip("🎨 Paper Color", false) { onOpenPaperColors() })
        root.addView(vaultScroll)

        root.addView(sectionLabel("System & Photos"))
        val (sysScroll, sysRow) = chipRow()
        sysRow.addView(chip("👁 Hide Bar 3.5s", false) { onHideBarForScreenshot() })
        sysRow.addView(chip("💾 Save PNG to Photos", false) { onSaveToPhotos() })
        root.addView(sysScroll)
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
        autoCorrectEnabled: Boolean,
        toolbarOpacity: Float,
        smartAutoFade: Boolean,
        shrinkTwoTools: Boolean,
        clearOnHand: Boolean,
        toolbarSize: ToolbarSize,
        dockEdge: ToolbarDockEdge,
        customStickers: List<String>,
        onSelectTool: (OverlayTool) -> Unit,
        onSelectLaser: (LaserMode) -> Unit,
        onSelectSticker: (String) -> Unit,
        onAddCustomSticker: () -> Unit,
        onToggleSnap15: () -> Unit,
        onOpenAutoCorrect: () -> Unit,
        onOpenShortcutRing: () -> Unit,
        onRedo: () -> Unit,
        onOpenCaptureMenu: () -> Unit,
        onScreenshotHide: () -> Unit,
        onOpenTimer: () -> Unit,
        onSavePng: () -> Unit,
        onCycleOpacity: () -> Unit,
        onToggleSmartFade: () -> Unit,
        onToggleShrinkTwoTools: () -> Unit,
        onToggleClearOnHand: () -> Unit,
        onCycleBarSize: () -> Unit,
        onCycleDockEdge: () -> Unit,
        onStopOverlay: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val root = createPanelContainer("More Tools & Smart Bar", onClose)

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
        sRow.addView(chip("✍ Auto-Text", autoCorrectEnabled) { onOpenAutoCorrect() })
        sRow.addView(chip("⭕ Ring", false, proLocked = !isPremium) { onOpenShortcutRing() })
        sRow.addView(chip(if (angleSnap15) "15° Snap: ON" else "15° Snap: OFF", angleSnap15) { onToggleSnap15() })
        root.addView(sScroll)

        root.addView(sectionLabel("Laser & Stickers (${customStickers.size}/${if (isPremium) 100 else 8})"))
        val (lScroll, lRow) = chipRow()
        lRow.addView(chip("Laser 1-Color", activeTool == OverlayTool.LASER && laserMode == LaserMode.SINGLE_COLOR) {
            onSelectLaser(LaserMode.SINGLE_COLOR)
        })
        lRow.addView(chip("Rainbow Laser", activeTool == OverlayTool.LASER && laserMode == LaserMode.RAINBOW) {
            onSelectLaser(LaserMode.RAINBOW)
        })
        lRow.addView(chip("+ Sticker", false) { onAddCustomSticker() })
        customStickers.forEach { glyph ->
            lRow.addView(chip(glyph, false) { onSelectSticker(glyph) })
        }
        root.addView(lScroll)

        root.addView(sectionLabel("Smart Transparent Bar"))
        val (bScroll, bRow) = chipRow()
        bRow.addView(chip("Glass: ${(toolbarOpacity * 100).roundToInt()}%", false) { onCycleOpacity() })
        bRow.addView(chip(if (smartAutoFade) "Auto-Fade: ON" else "Auto-Fade: OFF", smartAutoFade) { onToggleSmartFade() })
        bRow.addView(chip("2-Tool Pill", shrinkTwoTools, proLocked = !isPremium) { onToggleShrinkTwoTools() })
        bRow.addView(chip("Clear on Hand", clearOnHand, proLocked = !isPremium) { onToggleClearOnHand() })
        root.addView(bScroll)

        root.addView(sectionLabel("Overlay & Capture"))
        val (aScroll, aRow) = chipRow()
        aRow.addView(chip("Redo", false) { onRedo() })
        aRow.addView(chip("📸 Capture & PDF", true) { onOpenCaptureMenu() })
        aRow.addView(chip("👁 Hide 3.5s", false) { onScreenshotHide() })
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
