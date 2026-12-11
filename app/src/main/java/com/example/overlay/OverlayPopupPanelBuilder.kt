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
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.example.model.EraserMode
import com.example.model.FloatingButtonStyle
import com.example.model.HandwritingLanguageOption
import com.example.model.LaserMode
import com.example.model.LinePattern
import com.example.model.OverlayPaperStyle
import com.example.model.PenStyle
import com.example.model.SavedColorPalette
import com.example.model.SavedPenPreset
import com.example.model.StylusQuickMenuAction
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarItemId
import com.example.model.ToolbarSize
import com.example.model.overlayPaperColorOptions
import kotlin.math.abs
import kotlin.math.roundToInt

internal class OverlayPopupPanelBuilder(
    private val context: Context,
    private val isDark: Boolean,
    private val panelOpacity: Float = 0.88f,
) {
    private val alphaByte = (panelOpacity.coerceIn(0.45f, 0.98f) * 255f).roundToInt()
    private val bgColor = if (isDark) {
        Color.argb(alphaByte, 15, 31, 44)
    } else {
        Color.argb(alphaByte, 248, 252, 255)
    }
    private val cardColor = if (isDark) 0xCC1E3548.toInt() else 0xDDE5F1FA.toInt()
    private val textPrimary = if (isDark) 0xFFF1F7FB.toInt() else 0xFF0F2433.toInt()
    private val textSecondary = if (isDark) 0xFF9FB8C9.toInt() else 0xFF476275.toInt()
    private val accentTeal = 0xFF0B6E7A.toInt()
    private val borderStroke = if (isDark) 0x8834D399.toInt() else 0x660B6E7A.toInt()

    /**
     * Creates a frosted glass popup panel with a header and a vertically scrollable body
     * so even full customizers (HSV sliders + size + palettes + saved presets) fit cleanly
     * on any screen size without clipping off-screen.
     */
    fun createPanelContainer(
        title: String,
        onClose: () -> Unit,
    ): Pair<LinearLayout, LinearLayout> {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(11), dp(13), dp(11))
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
            setPadding(0, 0, 0, dp(4))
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

        val maxBodyH = (context.resources.displayMetrics.heightPixels * 0.56f).roundToInt().coerceAtLeast(dp(220))
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(body)
        // Enforce bounded height when panels are tall
        scroll.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (v.height > maxBodyH) {
                v.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    maxBodyH
                )
            }
        }
        root.addView(scroll)
        return root to body
    }

    fun sectionLabel(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(textSecondary)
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
            ).apply { marginEnd = dp(6); bottomMargin = dp(2) }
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
            layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = dp(7) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(colorArgb)
                setStroke(dp(if (selected) 3 else 1), if (selected) accentTeal else 0x55000000)
            }
            setOnClickListener { onClick() }
        }
    }

    /**
     * Smooth live thickness slider with preset chips + continuous 1dp..maxDp SeekBar.
     */
    private fun addThicknessControl(
        container: LinearLayout,
        label: String,
        minDp: Int,
        maxDp: Int,
        currentDp: Float,
        presets: List<Pair<Float, String>>,
        onLiveChange: (Float) -> Unit,
        onCommitted: (Float) -> Unit,
    ) {
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(context).apply {
            text = label
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val valueTv = TextView(context).apply {
            text = "${currentDp.roundToInt()} dp"
            setTextColor(accentTeal)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
        }
        header.addView(valueTv)
        container.addView(header)

        val (wScroll, wRow) = chipRow()
        presets.forEach { (w, lbl) ->
            wRow.addView(chip(lbl, abs(currentDp - w) < 1.5f) {
                onLiveChange(w)
                onCommitted(w)
            })
        }
        container.addView(wScroll)

        val seek = SeekBar(context).apply {
            max = (maxDp - minDp).coerceAtLeast(1)
            progress = (currentDp.roundToInt() - minDp).coerceIn(0, max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val v = (minDp + progress).toFloat()
                    valueTv.text = "${v.roundToInt()} dp"
                    if (fromUser) onLiveChange(v)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val v = (minDp + (seekBar?.progress ?: 0)).toFloat()
                    onCommitted(v)
                }
            })
        }
        container.addView(seek)
    }

    /**
     * Smooth live percentage SeekBar (e.g. Ink/Highlighter Opacity 15%..100%).
     */
    private fun addOpacityControl(
        container: LinearLayout,
        label: String,
        minPct: Int,
        maxPct: Int,
        currentOpacity: Float,
        onLiveChange: (Float) -> Unit,
        onCommitted: (Float) -> Unit,
    ) {
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(context).apply {
            text = label
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val pctNow = (currentOpacity * 100f).roundToInt().coerceIn(minPct, maxPct)
        val valueTv = TextView(context).apply {
            text = "$pctNow%"
            setTextColor(accentTeal)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
        }
        header.addView(valueTv)
        container.addView(header)

        val seek = SeekBar(context).apply {
            max = (maxPct - minPct).coerceAtLeast(1)
            progress = (pctNow - minPct).coerceIn(0, max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val pct = minPct + progress
                    valueTv.text = "$pct%"
                    if (fromUser) onLiveChange(pct / 100f)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val pct = minPct + (seekBar?.progress ?: 0)
                    onCommitted(pct / 100f)
                }
            })
        }
        container.addView(seek)
    }

    /**
     * Unlimited HSV Custom Color Picker right inside every drawing tool popup!
     * Lets users mix any 16M color (Hue + Saturation + Brightness) with instant live preview
     * and one-tap pinning to the active palette swatches.
     */
    private fun addUnlimitedColorBlock(
        container: LinearLayout,
        activeColor: Int,
        palette: IntArray,
        onLiveColor: (Int) -> Unit,
        onSelectColor: (Int) -> Unit,
        onPinCustomColor: ((Int) -> Unit)? = null,
        extraActions: ((LinearLayout) -> Unit)? = null,
    ) {
        val hsv = FloatArray(3)
        Color.colorToHSV(activeColor, hsv)
        var hue = hsv[0]
        var sat = hsv[1].coerceAtLeast(0.15f)
        var bri = hsv[2].coerceAtLeast(0.15f)
        var currentColor = activeColor

        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(4))
        }
        titleRow.addView(TextView(context).apply {
            text = "Colors & Unlimited Custom Mixer"
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val previewDot = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(currentColor)
                setStroke(dp(1), 0x66000000)
            }
        }
        val hexTv = TextView(context).apply {
            text = String.format("#%06X", currentColor and 0xFFFFFF)
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
        }
        titleRow.addView(previewDot)
        titleRow.addView(hexTv)
        container.addView(titleRow)

        val (cScroll, cRow) = chipRow()
        palette.forEach { c ->
            cRow.addView(colorSwatch(c, c == activeColor) { onSelectColor(c) })
        }
        extraActions?.invoke(cRow)
        container.addView(cScroll)

        // Spectrum Hue Gradient Strip + Hue / Sat / Bright SeekBars
        val spectrum = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(8)
            ).apply { topMargin = dp(6); bottomMargin = dp(2) }
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.RED, Color.YELLOW, Color.GREEN,
                    Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED
                )
            ).apply { cornerRadius = dp(4).toFloat() }
        }
        container.addView(spectrum)

        fun updateMixedColor(fromUser: Boolean) {
            currentColor = Color.HSVToColor(floatArrayOf(hue, sat, bri))
            (previewDot.background as? GradientDrawable)?.setColor(currentColor)
            hexTv.text = String.format("#%06X", currentColor and 0xFFFFFF)
            if (fromUser) onLiveColor(currentColor)
        }

        fun sliderRow(label: String, maxVal: Int, initVal: Int, onChange: (Int, Boolean) -> Unit) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(TextView(context).apply {
                text = label
                setTextColor(textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(dp(44), LinearLayout.LayoutParams.WRAP_CONTENT)
            })
            val sb = SeekBar(context).apply {
                max = maxVal
                progress = initVal.coerceIn(0, maxVal)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                        onChange(p, fromUser)
                    }

                    override fun onStartTrackingTouch(s: SeekBar?) = Unit
                    override fun onStopTrackingTouch(s: SeekBar?) {
                        onSelectColor(currentColor)
                    }
                })
            }
            row.addView(sb)
            container.addView(row)
        }

        sliderRow("Hue", 360, hue.roundToInt()) { p, u ->
            hue = p.toFloat()
            updateMixedColor(u)
        }
        sliderRow("Sat", 100, (sat * 100f).roundToInt()) { p, u ->
            sat = (p / 100f).coerceIn(0f, 1f)
            updateMixedColor(u)
        }
        sliderRow("Bright", 90, ((bri - 0.1f) * 100f).roundToInt()) { p, u ->
            bri = (0.1f + p / 100f).coerceIn(0.1f, 1f)
            updateMixedColor(u)
        }

        if (onPinCustomColor != null) {
            val (pinScroll, pinRow) = chipRow()
            pinRow.addView(chip("+ Add Color to Bar Swatches", false) {
                onPinCustomColor(currentColor)
            })
            container.addView(pinScroll)
        }
    }

    fun buildPenPopup(
        isPremium: Boolean,
        activeStyle: PenStyle,
        activePattern: LinePattern,
        activeWidthDp: Float,
        activeOpacity: Float,
        activeColor: Int,
        palette: IntArray,
        savedPalettes: List<SavedColorPalette>,
        myPens: List<SavedPenPreset>,
        autoCorrectEnabled: Boolean,
        angleSnap15: Boolean,
        onToggleAutoCorrect: () -> Unit,
        onToggleAngleSnap15: () -> Unit,
        onSelectStyle: (PenStyle) -> Unit,
        onSelectPattern: (LinePattern) -> Unit,
        onLiveWidth: (Float) -> Unit,
        onSelectWidth: (Float) -> Unit,
        onLiveOpacity: (Float) -> Unit,
        onSelectOpacity: (Float) -> Unit,
        onLiveColor: (Int) -> Unit,
        onSelectColor: (Int) -> Unit,
        onPinCustomColor: (Int) -> Unit,
        onRefreshPalette: () -> Unit,
        onSavePalette: () -> Unit,
        onApplySavedPalette: (SavedColorPalette) -> Unit,
        onApplyPreset: (SavedPenPreset) -> Unit,
        onSaveCurrentToMyPens: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val titleName = when (activeStyle) {
            PenStyle.FOUNTAIN -> "Fountain Pen Options"
            PenStyle.CALLIGRAPHY -> "Calligraphy Nib Options"
            PenStyle.PENCIL -> "Pencil Sketch Options"
            PenStyle.BRUSH -> "Brush Pen Options"
            PenStyle.NORMAL -> "Pen Studio & Customizer"
        }
        val (root, body) = createPanelContainer(titleName, onClose)

        body.addView(sectionLabel("Pen Nib & Smart Features"))
        val (styleScroll, styleRow) = chipRow()
        PenStyle.entries.forEach { st ->
            styleRow.addView(chip(st.name.lowercase().replaceFirstChar { it.uppercase() }, activeStyle == st) {
                onSelectStyle(st)
            })
        }
        styleRow.addView(chip("✍ AutoTxt", autoCorrectEnabled) { onToggleAutoCorrect() })
        styleRow.addView(chip(if (angleSnap15) "15° Snap ✓" else "15° Snap", angleSnap15) { onToggleAngleSnap15() })
        body.addView(styleScroll)

        body.addView(sectionLabel("Line Pattern"))
        val (patScroll, patRow) = chipRow()
        LinePattern.entries.forEach { pat ->
            patRow.addView(chip(pat.name.lowercase().replaceFirstChar { it.uppercase() }, activePattern == pat) {
                onSelectPattern(pat)
            })
        }
        body.addView(patScroll)

        addThicknessControl(
            container = body,
            label = "Tip Thickness (1–48 dp)",
            minDp = 1,
            maxDp = 48,
            currentDp = activeWidthDp,
            presets = listOf(2f to "Fine", 5f to "Medium", 10f to "Bold", 18f to "Brush", 28f to "Poster"),
            onLiveChange = onLiveWidth,
            onCommitted = onSelectWidth
        )

        addOpacityControl(
            container = body,
            label = "Ink Opacity",
            minPct = 15,
            maxPct = 100,
            currentOpacity = activeOpacity,
            onLiveChange = onLiveOpacity,
            onCommitted = onSelectOpacity
        )

        addUnlimitedColorBlock(
            container = body,
            activeColor = activeColor,
            palette = palette,
            onLiveColor = onLiveColor,
            onSelectColor = onSelectColor,
            onPinCustomColor = onPinCustomColor,
            extraActions = { row ->
                row.addView(chip("🎲 Mix", false) { onRefreshPalette() })
                row.addView(chip("+ Save Pal", false) { onSavePalette() })
            }
        )

        if (savedPalettes.isNotEmpty()) {
            body.addView(sectionLabel("Saved Palettes (${savedPalettes.size})"))
            val (spScroll, spRow) = chipRow()
            savedPalettes.forEach { sp ->
                spRow.addView(chip(sp.name, sp.colorsArgb.contains(activeColor)) { onApplySavedPalette(sp) })
            }
            body.addView(spScroll)
        }

        body.addView(sectionLabel("Saved Custom Pens (${myPens.size})"))
        val (mpScroll, mpRow) = chipRow()
        mpRow.addView(chip("+ Save Current Pen", selected = false) { onSaveCurrentToMyPens() })
        myPens.forEach { preset ->
            mpRow.addView(chip(preset.name, selected = preset.colorArgb == activeColor && preset.penStyle == activeStyle) {
                onApplyPreset(preset)
            })
        }
        body.addView(mpScroll)
        return root
    }

    fun buildHighlighterPopup(
        activeOpacity: Float,
        activeWidthDp: Float,
        activeColor: Int,
        palette: IntArray,
        onLiveOpacity: (Float) -> Unit,
        onOpacity: (Float) -> Unit,
        onLiveWidth: (Float) -> Unit,
        onWidth: (Float) -> Unit,
        onLiveColor: (Int) -> Unit,
        onColor: (Int) -> Unit,
        onPinCustomColor: (Int) -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val (root, body) = createPanelContainer("Highlighter Studio", onClose)

        addOpacityControl(
            container = body,
            label = "Highlighter Transparency",
            minPct = 15,
            maxPct = 85,
            currentOpacity = activeOpacity,
            onLiveChange = onLiveOpacity,
            onCommitted = onOpacity
        )

        addThicknessControl(
            container = body,
            label = "Chisel Tip Size",
            minDp = 4,
            maxDp = 56,
            currentDp = activeWidthDp,
            presets = listOf(6f to "Narrow", 12f to "Wide", 20f to "Broad", 32f to "Banner"),
            onLiveChange = onLiveWidth,
            onCommitted = onWidth
        )

        addUnlimitedColorBlock(
            container = body,
            activeColor = activeColor,
            palette = palette,
            onLiveColor = onLiveColor,
            onSelectColor = onColor,
            onPinCustomColor = onPinCustomColor
        )
        return root
    }

    fun buildShapePopup(
        activeShape: OverlayTool,
        activePattern: LinePattern,
        activeWidthDp: Float,
        activeColor: Int,
        angleSnap15: Boolean,
        palette: IntArray,
        onSelectShape: (OverlayTool) -> Unit,
        onSelectPattern: (LinePattern) -> Unit,
        onToggleAngleSnap15: () -> Unit,
        onLiveWidth: (Float) -> Unit,
        onSelectWidth: (Float) -> Unit,
        onLiveColor: (Int) -> Unit,
        onSelectColor: (Int) -> Unit,
        onPinCustomColor: (Int) -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val (root, body) = createPanelContainer("Shape & Geometry Options", onClose)

        body.addView(sectionLabel("Select Shape"))
        val (sScroll, sRow) = chipRow()
        listOf(
            OverlayTool.LINE to "╱ Line",
            OverlayTool.ARROW to "↗ Arrow",
            OverlayTool.RECT to "▭ Rectangle",
            OverlayTool.CIRCLE to "◯ Circle",
        ).forEach { (tool, lbl) ->
            sRow.addView(chip(lbl, activeShape == tool) { onSelectShape(tool) })
        }
        body.addView(sScroll)

        body.addView(sectionLabel("Stroke Pattern & Snap"))
        val (pScroll, pRow) = chipRow()
        LinePattern.entries.forEach { pat ->
            pRow.addView(chip(pat.name.lowercase().replaceFirstChar { it.uppercase() }, activePattern == pat) {
                onSelectPattern(pat)
            })
        }
        pRow.addView(chip(if (angleSnap15) "15° Snap: ON" else "15° Snap: OFF", angleSnap15) {
            onToggleAngleSnap15()
        })
        body.addView(pScroll)

        addThicknessControl(
            container = body,
            label = "Shape Stroke Width",
            minDp = 2,
            maxDp = 36,
            currentDp = activeWidthDp,
            presets = listOf(3f to "Thin", 6f to "Medium", 12f to "Bold", 20f to "Heavy"),
            onLiveChange = onLiveWidth,
            onCommitted = onSelectWidth
        )

        addUnlimitedColorBlock(
            container = body,
            activeColor = activeColor,
            palette = palette,
            onLiveColor = onLiveColor,
            onSelectColor = onSelectColor,
            onPinCustomColor = onPinCustomColor
        )
        return root
    }

    fun buildLaserPopup(
        activeLaserMode: LaserMode,
        activeWidthDp: Float,
        activeColor: Int,
        palette: IntArray,
        onSelectLaserMode: (LaserMode) -> Unit,
        onLiveWidth: (Float) -> Unit,
        onSelectWidth: (Float) -> Unit,
        onLiveColor: (Int) -> Unit,
        onSelectColor: (Int) -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val (root, body) = createPanelContainer("Laser Pointer Options", onClose)

        body.addView(sectionLabel("Trail Style"))
        val (mScroll, mRow) = chipRow()
        mRow.addView(chip("🔴 Single Glow", activeLaserMode == LaserMode.SINGLE_COLOR) {
            onSelectLaserMode(LaserMode.SINGLE_COLOR)
        })
        mRow.addView(chip("🌈 Rainbow Trail", activeLaserMode == LaserMode.RAINBOW) {
            onSelectLaserMode(LaserMode.RAINBOW)
        })
        body.addView(mScroll)

        addThicknessControl(
            container = body,
            label = "Beam Size",
            minDp = 3,
            maxDp = 32,
            currentDp = activeWidthDp,
            presets = listOf(4f to "Fine", 8f to "Beam", 14f to "Saber"),
            onLiveChange = onLiveWidth,
            onCommitted = onSelectWidth
        )

        addUnlimitedColorBlock(
            container = body,
            activeColor = activeColor,
            palette = palette,
            onLiveColor = onLiveColor,
            onSelectColor = onSelectColor
        )
        return root
    }

    fun buildStickerPopup(
        customStickers: List<String>,
        onSelectSticker: (String) -> Unit,
        onAddCustomSticker: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val (root, body) = createPanelContainer("Stickers & Stamps (${customStickers.size})", onClose)
        val (topScroll, topRow) = chipRow()
        topRow.addView(chip("+ Add Custom Emoji / Text", true) { onAddCustomSticker() })
        body.addView(topScroll)

        body.addView(sectionLabel("Tap Any Sticker to Stamp"))
        customStickers.chunked(6).forEach { chunk ->
            val (sScroll, sRow) = chipRow()
            chunk.forEach { glyph ->
                sRow.addView(chip(glyph, false) { onSelectSticker(glyph) })
            }
            body.addView(sScroll)
        }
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
        val (root, body) = createPanelContainer("Any-Language Handwriting Auto-Correct", onClose)

        val (toggleScroll, toggleRow) = chipRow()
        toggleRow.addView(chip(if (autoCorrectEnabled) "Auto-Correct Pen: ON" else "Auto-Correct Pen: OFF", autoCorrectEnabled) {
            onToggleAutoCorrect()
        })
        toggleRow.addView(chip("✍ Convert Recent Ink", false) {
            onConvertRecentInkNow()
        })
        body.addView(toggleScroll)

        body.addView(sectionLabel("Handwriting Language (ML Kit + Offline Spellcheck)"))
        val (langScroll, langRow) = chipRow()
        HandwritingLanguageOption.entries.forEach { opt ->
            langRow.addView(chip(opt.displayLabel, selectedLangTag == opt.tag) {
                onSelectLanguageTag(opt.tag)
            })
        }
        body.addView(langScroll)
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
        onOpenFloatingButtonCustomizer: (() -> Unit)? = null,
        onClose: () -> Unit,
    ): LinearLayout {
        val (root, body) = createPanelContainer(
            if (isCustomizing) "Customize Quick Point Menu" else "Quick Point Menu",
            onClose
        )

        body.addView(sectionLabel("Your Quick Tools (${customActions.size})"))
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
            body.addView(scroll)
        }

        body.addView(sectionLabel("Quick Colors & Menu Edit"))
        val (cScroll, cRow) = chipRow()
        quickColors.forEach { argb ->
            cRow.addView(colorSwatch(argb, argb == activeColor) { onSelectColor(argb) })
        }
        cRow.addView(chip(if (isCustomizing) "✓ Done" else "⚙ Edit Tools", isCustomizing) { onToggleCustomizeMode() })
        if (onOpenFloatingButtonCustomizer != null) {
            cRow.addView(chip("🔘 Button Types", false) { onOpenFloatingButtonCustomizer() })
        }
        body.addView(cScroll)

        if (isCustomizing) {
            body.addView(sectionLabel("Tap Any Action to Add / Remove (All 18 Available)"))
            StylusQuickMenuAction.entries.chunked(3).forEach { chunk ->
                val (scroll, row) = chipRow()
                chunk.forEach { act ->
                    row.addView(chip("${act.glyph} ${act.shortLabel}", act in customActions) {
                        onToggleCustomAction(act)
                    })
                }
                body.addView(scroll)
            }
            val (rScroll, rRow) = chipRow()
            rRow.addView(chip("↺ Reset Default", false) { onResetCustomMenu() })
            body.addView(rScroll)
        } else if (myPens.isNotEmpty()) {
            body.addView(sectionLabel("Saved Pens (${myPens.size})"))
            val (r2Scroll, r2Row) = chipRow()
            r2Row.addView(chip("✍ AutoTxt", autoCorrectEnabled) { onToggleAutoCorrect() })
            myPens.take(10).forEach { p ->
                r2Row.addView(chip("• ${p.name}", false) { onApplyPreset(p) })
            }
            body.addView(r2Scroll)
        }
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
        val (root, body) = createPanelContainer("Paper, Color & Ruler", onClose)
        body.addView(sectionLabel("Background Sheet"))
        val (pScroll, pRow) = chipRow()
        OverlayPaperStyle.entries.forEach { paper ->
            val locked = paper.isPremium && !isPremium
            val label = paper.name.lowercase().replace("_", " ").replaceFirstChar { it.uppercase() }
            pRow.addView(chip(label, activePaper == paper, locked) { onSelectPaper(paper) })
        }
        body.addView(pScroll)

        body.addView(sectionLabel("Paper Color (Auto-switches from Transparent)"))
        val (cScroll, cRow) = chipRow()
        overlayPaperColorOptions.forEach { (_, argb) ->
            cRow.addView(colorSwatch(argb, activePaperColorArgb == argb) { onSelectPaperColor(argb) })
        }
        body.addView(cScroll)

        addOpacityControl(
            container = body,
            label = "Paper Opacity",
            minPct = 45,
            maxPct = 100,
            currentOpacity = activePaperOpacity,
            onLiveChange = onSelectPaperOpacity,
            onCommitted = onSelectPaperOpacity
        )

        body.addView(sectionLabel("Geometry Aid"))
        val (rScroll, rRow) = chipRow()
        rRow.addView(
            chip(
                if (rulerVisible) "Hide Ruler" else "Show Ruler",
                selected = rulerVisible,
                proLocked = !isPremium
            ) { onToggleRuler() }
        )
        body.addView(rScroll)
        return root
    }

    fun buildCapturePopup(
        captureCount: Int,
        recordingCount: Int,
        isRecording: Boolean,
        slideIndex: Int,
        slideCount: Int,
        onCaptureScreen: () -> Unit,
        onCaptureRegionCrop: () -> Unit,
        onCapturePaper: () -> Unit,
        onExportAllSlidesPdf: () -> Unit,
        onToggleRecording: () -> Unit,
        onHideBarForScreenshot: () -> Unit,
        onOpenPaperColors: () -> Unit,
        onOpenCaptureVault: () -> Unit,
        onSaveToPhotos: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val (root, body) = createPanelContainer("Capture, Crop, Record & PDF", onClose)

        body.addView(sectionLabel("Screen & Paper Capture"))
        val (capScroll, capRow) = chipRow()
        capRow.addView(chip("📱 Full Screen", true) { onCaptureScreen() })
        capRow.addView(chip("✂ Crop Region", true) { onCaptureRegionCrop() })
        capRow.addView(chip("📄 Paper Shot", true) { onCapturePaper() })
        body.addView(capScroll)

        body.addView(sectionLabel("Lesson Recorder & Multi-Page Slides ($slideCount)"))
        val (recScroll, recRow) = chipRow()
        recRow.addView(
            chip(
                if (isRecording) "■ Stop Recording" else "🎥 Record Lesson + Mic",
                selected = isRecording
            ) { onToggleRecording() }
        )
        recRow.addView(
            chip("📚 All $slideCount Slides → PDF", false) { onExportAllSlidesPdf() }
        )
        body.addView(recScroll)

        body.addView(sectionLabel("Vault ($captureCount Shots • $recordingCount Videos)"))
        val (vaultScroll, vaultRow) = chipRow()
        vaultRow.addView(chip("🗂 Open Vault & Videos", false) { onOpenCaptureVault() })
        vaultRow.addView(chip("🎨 Paper Color", false) { onOpenPaperColors() })
        body.addView(vaultScroll)

        body.addView(sectionLabel("System & Photos • Slide ${slideIndex + 1}/$slideCount"))
        val (sysScroll, sysRow) = chipRow()
        sysRow.addView(chip("👁 Hide Bar 3.5s", false) { onHideBarForScreenshot() })
        sysRow.addView(chip("💾 Save PNG to Photos", false) { onSaveToPhotos() })
        body.addView(sysScroll)
        return root
    }

    fun buildEraserPopup(
        activeMode: EraserMode,
        activeWidthDp: Float,
        onSelectMode: (EraserMode) -> Unit,
        onLiveWidth: (Float) -> Unit,
        onSelectWidth: (Float) -> Unit,
        onUndo: () -> Unit,
        onRedo: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val (root, body) = createPanelContainer("Eraser Options", onClose)

        body.addView(sectionLabel("Eraser Mode"))
        val (eScroll, eRow) = chipRow()
        eRow.addView(chip("🩹 Pixel", activeMode == EraserMode.PIXEL) { onSelectMode(EraserMode.PIXEL) })
        eRow.addView(chip("⌫ Stroke", activeMode == EraserMode.STROKE) { onSelectMode(EraserMode.STROKE) })
        eRow.addView(chip("🗑 Clear All", false) { onSelectMode(EraserMode.CLEAR_ALL) })
        body.addView(eScroll)

        addThicknessControl(
            container = body,
            label = "Eraser Tip Size",
            minDp = 6,
            maxDp = 72,
            currentDp = activeWidthDp,
            presets = listOf(8f to "Fine", 16f to "Medium", 28f to "Wide", 48f to "Jumbo"),
            onLiveChange = onLiveWidth,
            onCommitted = onSelectWidth
        )

        body.addView(sectionLabel("Quick History"))
        val (hScroll, hRow) = chipRow()
        hRow.addView(chip("↩ Undo", false) { onUndo() })
        hRow.addView(chip("↪ Redo", false) { onRedo() })
        body.addView(hScroll)
        return root
    }

    /**
     * Redesigned All-In-One Floating Hub opened from the Floating Button:
     * Mode toggle, Expand Bar, Live Color & Size, Instant Tools, Paper/Capture, and Customizer access.
     */
    fun buildFloatingHubPopup(
        isHandPassThrough: Boolean,
        isInkVisible: Boolean,
        activeTool: OverlayTool,
        activePenStyle: PenStyle,
        activeColor: Int,
        activeWidthDp: Float,
        autoCorrectEnabled: Boolean,
        floatingButtonStyle: FloatingButtonStyle,
        slideIndex: Int,
        slideCount: Int,
        isRecording: Boolean,
        palette: IntArray,
        myPens: List<SavedPenPreset>,
        quickActions: List<StylusQuickMenuAction>,
        captureCount: Int,
        onToggleHandPassThrough: () -> Unit,
        onExpandFullBar: () -> Unit,
        onOpenFloatingCustomizer: () -> Unit,
        onSelectToolWithOptions: (OverlayTool, PenStyle?) -> Unit,
        onOpenPenColorMixer: () -> Unit,
        onSelectColor: (Int) -> Unit,
        onSelectWidth: (Float) -> Unit,
        onUndo: () -> Unit,
        onRedo: () -> Unit,
        onClearAll: () -> Unit,
        onPrevSlide: () -> Unit,
        onNextSlide: () -> Unit,
        onAddSlide: () -> Unit,
        onExportSlidesPdf: () -> Unit,
        onToggleRecording: () -> Unit,
        onOpenCropCapture: () -> Unit,
        onOpenPaper: () -> Unit,
        onOpenCapture: () -> Unit,
        onToggleRuler: () -> Unit,
        onToggleAutoCorrect: () -> Unit,
        onToggleInkVisibility: () -> Unit,
        onApplyPreset: (SavedPenPreset) -> Unit,
        onExecuteQuickAction: (StylusQuickMenuAction) -> Unit,
        onStopOverlay: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val (root, body) = createPanelContainer("⚡ ScreenInk Floating Hub", onClose)

        // 1. Primary Mode & Bar Switch Row
        body.addView(sectionLabel("Quick Controls (${floatingButtonStyle.displayName})"))
        val (topScroll, topRow) = chipRow()
        topRow.addView(
            chip(
                if (isHandPassThrough) "✋ Using Screen (Tap to Draw)" else "✎ Draw Mode (Tap for Screen)",
                selected = !isHandPassThrough
            ) { onToggleHandPassThrough() }
        )
        topRow.addView(chip("⛶ Expand Bar", false) { onExpandFullBar() })
        topRow.addView(chip("🎛 Customize Button", true) { onOpenFloatingCustomizer() })
        body.addView(topScroll)

        // 1b. Multi-Page Slides & Quick Record/Crop Strip
        body.addView(sectionLabel("Slides (${slideIndex + 1}/$slideCount) • Capture & Record"))
        val (slideScroll, slideRow) = chipRow()
        slideRow.addView(chip("◀ Prev", false) { onPrevSlide() })
        slideRow.addView(chip("${slideIndex + 1}/$slideCount", true) {})
        slideRow.addView(chip("Next ▶", false) { onNextSlide() })
        slideRow.addView(chip("+ Slide", false) { onAddSlide() })
        slideRow.addView(chip("✂ Crop", true) { onOpenCropCapture() })
        slideRow.addView(
            chip(if (isRecording) "■ Stop Rec" else "🎥 Rec", isRecording) { onToggleRecording() }
        )
        slideRow.addView(chip("📚 Slides→PDF", false) { onExportSlidesPdf() })
        body.addView(slideScroll)

        // 2. Live Ink Color + Quick Sizes + Undo/Redo
        body.addView(sectionLabel("Quick Color, Size & History"))
        val (colScroll, colRow) = chipRow()
        palette.forEach { argb ->
            colRow.addView(colorSwatch(argb, argb == activeColor) { onSelectColor(argb) })
        }
        colRow.addView(chip("🌈 Mixer", false) { onOpenPenColorMixer() })
        body.addView(colScroll)

        val (histScroll, histRow) = chipRow()
        listOf(3f to "0.5 Fine", 6f to "0.7 Med", 11f to "1.2 Bold", 18f to "Heavy").forEach { (w, lbl) ->
            histRow.addView(chip(lbl, abs(activeWidthDp - w) < 1.8f) { onSelectWidth(w) })
        }
        histRow.addView(chip("↩ Undo", false) { onUndo() })
        histRow.addView(chip("↪ Redo", false) { onRedo() })
        histRow.addView(chip("🗑 Clear", false) { onClearAll() })
        body.addView(histScroll)

        // 3. All Writing, Drawing & Shape Tools (opens contextual options directly)
        body.addView(sectionLabel("Tools (Tap for Tool & Options)"))
        val toolRows = listOf(
            listOf(
                Triple("✎ Pen", !isHandPassThrough && activeTool == OverlayTool.PEN && activePenStyle == PenStyle.NORMAL) {
                    onSelectToolWithOptions(OverlayTool.PEN, PenStyle.NORMAL)
                },
                Triple("✏ Pencil", !isHandPassThrough && activeTool == OverlayTool.PEN && activePenStyle == PenStyle.PENCIL) {
                    onSelectToolWithOptions(OverlayTool.PEN, PenStyle.PENCIL)
                },
                Triple("✒ Fountain", !isHandPassThrough && activeTool == OverlayTool.PEN && activePenStyle == PenStyle.FOUNTAIN) {
                    onSelectToolWithOptions(OverlayTool.PEN, PenStyle.FOUNTAIN)
                },
                Triple("🖍 Highlight", !isHandPassThrough && activeTool == OverlayTool.HIGHLIGHTER) {
                    onSelectToolWithOptions(OverlayTool.HIGHLIGHTER, null)
                }
            ),
            listOf(
                Triple("⌫ Eraser", !isHandPassThrough && activeTool == OverlayTool.ERASER) {
                    onSelectToolWithOptions(OverlayTool.ERASER, null)
                },
                Triple("↗ Shapes", !isHandPassThrough && activeTool in setOf(OverlayTool.LINE, OverlayTool.ARROW, OverlayTool.RECT, OverlayTool.CIRCLE)) {
                    onSelectToolWithOptions(OverlayTool.ARROW, null)
                },
                Triple("🔴 Laser", !isHandPassThrough && activeTool == OverlayTool.LASER) {
                    onSelectToolWithOptions(OverlayTool.LASER, null)
                },
                Triple("T Text", !isHandPassThrough && activeTool == OverlayTool.TEXT) {
                    onSelectToolWithOptions(OverlayTool.TEXT, null)
                }
            ),
            listOf(
                Triple("⭐ Sticker", !isHandPassThrough && activeTool == OverlayTool.STICKER) {
                    onSelectToolWithOptions(OverlayTool.STICKER, null)
                },
                Triple("➰ Lasso", !isHandPassThrough && activeTool == OverlayTool.LASSO) {
                    onSelectToolWithOptions(OverlayTool.LASSO, null)
                },
                Triple("📄 Paper Color", false) { onOpenPaper() },
                Triple("📸 Shot ($captureCount)", true) { onOpenCapture() }
            )
        )
        toolRows.forEach { rowItems ->
            val (tScroll, tRow) = chipRow()
            rowItems.forEach { (lbl, sel, act) ->
                tRow.addView(chip(lbl, sel) { act() })
            }
            body.addView(tScroll)
        }

        // 4. Smart Aids & Custom Pinned Actions
        body.addView(sectionLabel("Smart Aids & Pinned Actions"))
        val (aidScroll, aidRow) = chipRow()
        aidRow.addView(chip("📏 Ruler", false) { onToggleRuler() })
        aidRow.addView(chip("✍ AutoTxt", autoCorrectEnabled) { onToggleAutoCorrect() })
        aidRow.addView(chip(if (isInkVisible) "👁 Hide Ink" else "👁 Show Ink", !isInkVisible) { onToggleInkVisibility() })
        aidRow.addView(chip("✕ Close Overlay", false) { onStopOverlay() })
        body.addView(aidScroll)

        if (quickActions.isNotEmpty()) {
            val (qScroll, qRow) = chipRow()
            quickActions.forEach { act ->
                qRow.addView(chip("${act.glyph} ${act.shortLabel}", false) { onExecuteQuickAction(act) })
            }
            body.addView(qScroll)
        }

        if (myPens.isNotEmpty()) {
            body.addView(sectionLabel("My Saved Pens (${myPens.size})"))
            val (pScroll, pRow) = chipRow()
            myPens.forEach { preset ->
                pRow.addView(chip("• ${preset.name}", false) { onApplyPreset(preset) })
            }
            body.addView(pScroll)
        }

        return root
    }

    /**
     * Live Floating Button Type & Full Overlay Customizer — customize style, size, opacity,
     * accent color, label badge, edge snap, double-tap, all 29 toolbar tools & all 18 quick actions!
     */
    fun buildFloatingButtonCustomizePopup(
        activeButtonStyle: FloatingButtonStyle,
        buttonSizeDp: Int,
        buttonOpacity: Float,
        buttonAccentArgb: Int,
        showLabel: Boolean,
        edgeSnap: Boolean,
        doubleTapToggle: Boolean,
        isMinimized: Boolean,
        enabledTools: List<ToolbarItemId>,
        quickMenuActions: List<StylusQuickMenuAction>,
        onSelectButtonStyle: (FloatingButtonStyle) -> Unit,
        onLiveSizeDp: (Int) -> Unit,
        onCommitSizeDp: (Int) -> Unit,
        onLiveOpacity: (Float) -> Unit,
        onCommitOpacity: (Float) -> Unit,
        onSelectAccentColor: (Int) -> Unit,
        onToggleShowLabel: () -> Unit,
        onToggleEdgeSnap: () -> Unit,
        onToggleDoubleTap: () -> Unit,
        onSwitchMinimizedMode: (Boolean) -> Unit,
        onToggleToolbarTool: (ToolbarItemId) -> Unit,
        onEnableAllToolbarTools: () -> Unit,
        onResetToolbarTools: () -> Unit,
        onToggleQuickAction: (StylusQuickMenuAction) -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val (root, body) = createPanelContainer("🎛 Customize Floating Button & Tools", onClose)

        // Instant Mode Toggle so user sees Floating Button live immediately
        val (modeScroll, modeRow) = chipRow()
        modeRow.addView(
            chip(
                if (isMinimized) "🔘 Viewing Floating Button (Tap to Expand Bar)" else "✨ Preview Floating Button Mode Now",
                selected = isMinimized
            ) { onSwitchMinimizedMode(!isMinimized) }
        )
        body.addView(modeScroll)

        body.addView(sectionLabel("1. Floating Button Type (Tap Any Style to Apply Live)"))
        FloatingButtonStyle.entries.chunked(2).forEach { chunk ->
            val (bScroll, bRow) = chipRow()
            chunk.forEach { style ->
                bRow.addView(chip("${style.glyph} ${style.displayName}", style == activeButtonStyle) {
                    onSelectButtonStyle(style)
                })
            }
            body.addView(bScroll)
        }

        // Size control
        addThicknessControl(
            container = body,
            label = "2. Button Size (${buttonSizeDp}dp)",
            minDp = 44,
            maxDp = 78,
            currentDp = buttonSizeDp.toFloat(),
            presets = listOf(46f to "Compact", 54f to "Medium", 64f to "Large", 74f to "XL"),
            onLiveChange = { onLiveSizeDp(it.roundToInt()) },
            onCommitted = { onCommitSizeDp(it.roundToInt()) }
        )

        // Transparency control
        addOpacityControl(
            container = body,
            label = "3. Button Opacity",
            minPct = 35,
            maxPct = 100,
            currentOpacity = buttonOpacity,
            onLiveChange = onLiveOpacity,
            onCommitted = onCommitOpacity
        )

        // Accent color swatches
        body.addView(sectionLabel("4. Button Color / Glow Ring"))
        val buttonAccents = intArrayOf(
            0xFF0B6E7A.toInt(),
            0xFF2563EB.toInt(),
            0xFF7C3AED.toInt(),
            0xFFEC4899.toInt(),
            0xFFFF5A36.toInt(),
            0xFF059669.toInt(),
            0xFFF59E0B.toInt(),
            0xFF0F172A.toInt(),
        )
        val (aScroll, aRow) = chipRow()
        buttonAccents.forEach { argb ->
            aRow.addView(colorSwatch(argb, buttonAccentArgb == argb) { onSelectAccentColor(argb) })
        }
        body.addView(aScroll)

        // Behavior toggles
        body.addView(sectionLabel("5. Gestures & Badge"))
        val (gScroll, gRow) = chipRow()
        gRow.addView(chip(if (showLabel) "🏷 Show Labels: ON" else "🏷 Show Labels: OFF", showLabel) { onToggleShowLabel() })
        gRow.addView(chip(if (edgeSnap) "🧲 Edge Snap: ON" else "🧲 Edge Snap: OFF", edgeSnap) { onToggleEdgeSnap() })
        gRow.addView(chip(if (doubleTapToggle) "👆2x Tap Draw↔App: ON" else "👆2x Tap: OFF", doubleTapToggle) { onToggleDoubleTap() })
        body.addView(gScroll)

        body.addView(sectionLabel("6. Floating Toolbar Tools (${enabledTools.size}/${ToolbarItemId.entries.size})"))
        val (bulkScroll, bulkRow) = chipRow()
        bulkRow.addView(chip("+ Enable All 29", enabledTools.size == ToolbarItemId.entries.size) {
            onEnableAllToolbarTools()
        })
        bulkRow.addView(chip("↺ Reset Default", false) { onResetToolbarTools() })
        body.addView(bulkScroll)

        ToolbarItemId.entries.chunked(3).forEach { chunk ->
            val (tScroll, tRow) = chipRow()
            chunk.forEach { item ->
                tRow.addView(chip("${item.iconGlyph} ${item.shortLabel}", item in enabledTools) {
                    onToggleToolbarTool(item)
                })
            }
            body.addView(tScroll)
        }

        body.addView(sectionLabel("7. Floating Hub Quick Actions (${quickMenuActions.size}/${StylusQuickMenuAction.entries.size})"))
        StylusQuickMenuAction.entries.chunked(3).forEach { chunk ->
            val (qScroll, qRow) = chipRow()
            chunk.forEach { act ->
                qRow.addView(chip("${act.glyph} ${act.shortLabel}", act in quickMenuActions) {
                    onToggleQuickAction(act)
                })
            }
            body.addView(qScroll)
        }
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
        floatingButtonStyle: FloatingButtonStyle,
        enabledToolsCount: Int,
        customStickers: List<String>,
        onSelectTool: (OverlayTool) -> Unit,
        onSelectLaser: (LaserMode) -> Unit,
        onSelectSticker: (String) -> Unit,
        onAddCustomSticker: () -> Unit,
        onToggleSnap15: () -> Unit,
        onOpenAutoCorrect: () -> Unit,
        onOpenShortcutRing: () -> Unit,
        onOpenFloatingCustomizer: () -> Unit,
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
        val (root, body) = createPanelContainer("More Tools & Floating Setup", onClose)

        body.addView(sectionLabel("Floating Button & Toolbar Add-Ons"))
        val (custScroll, custRow) = chipRow()
        custRow.addView(chip("🔘 Type: ${floatingButtonStyle.displayName}", true) { onOpenFloatingCustomizer() })
        custRow.addView(chip("+ Add Tools ($enabledToolsCount/29)", true) { onOpenFloatingCustomizer() })
        body.addView(custScroll)

        body.addView(sectionLabel("Shapes & Smart Tools"))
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
        sRow.addView(chip("⭕ Ring", false) { onOpenShortcutRing() })
        sRow.addView(chip(if (angleSnap15) "15° Snap: ON" else "15° Snap: OFF", angleSnap15) { onToggleSnap15() })
        body.addView(sScroll)

        body.addView(sectionLabel("Laser & Stickers (${customStickers.size})"))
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
        body.addView(lScroll)

        body.addView(sectionLabel("Smart Transparent Bar"))
        val (bScroll, bRow) = chipRow()
        bRow.addView(chip("Glass: ${(toolbarOpacity * 100).roundToInt()}%", false) { onCycleOpacity() })
        bRow.addView(chip(if (smartAutoFade) "Auto-Fade: ON" else "Auto-Fade: OFF", smartAutoFade) { onToggleSmartFade() })
        bRow.addView(chip("2-Tool Pill", shrinkTwoTools, proLocked = !isPremium) { onToggleShrinkTwoTools() })
        bRow.addView(chip("Clear on Hand", clearOnHand, proLocked = !isPremium) { onToggleClearOnHand() })
        body.addView(bScroll)

        body.addView(sectionLabel("Overlay & Capture"))
        val (aScroll, aRow) = chipRow()
        aRow.addView(chip("Redo", false) { onRedo() })
        aRow.addView(chip("📸 Capture & PDF", true) { onOpenCaptureMenu() })
        aRow.addView(chip("👁 Hide 3.5s", false) { onScreenshotHide() })
        aRow.addView(chip("⏱ Timer", false, proLocked = !isPremium) { onOpenTimer() })
        aRow.addView(chip("💾 Save PNG", false) { onSavePng() })
        aRow.addView(chip("Size: ${toolbarSize.name.first()}", false) { onCycleBarSize() })
        aRow.addView(chip("Dock: ${dockEdge.name}", false) { onCycleDockEdge() })
        aRow.addView(chip("Close", false) { onStopOverlay() })
        body.addView(aScroll)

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
