package com.example.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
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
    private val panelOpacity: Float = 0.90f,
) {
    private val alphaByte = (panelOpacity.coerceIn(0.45f, 0.98f) * 255f).roundToInt()
    private val bgColor = if (isDark) {
        Color.argb(alphaByte, 22, 26, 34) // Obsidian Slate #161A22
    } else {
        Color.argb(alphaByte, 244, 241, 234) // Warm Sandstone #F4F1EA
    }
    private val cardColor = if (isDark) 0xE6202632.toInt() else 0xF2FFFDF9.toInt()
    private val cardBorder = if (isDark) 0xFF313949.toInt() else 0xFFD9D2C4.toInt()
    private val textPrimary = if (isDark) 0xFFF3F5F8.toInt() else 0xFF141619.toInt()
    private val textSecondary = if (isDark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt()
    private val accentCobalt = if (isDark) 0xFF6B98FF.toInt() else 0xFF1C4ED8.toInt()
    private val chipActiveBg = 0xFF1C4ED8.toInt()
    private val accentTerracotta = 0xFFD94E34.toInt()
    private val borderStroke = if (isDark) 0xAA313949.toInt() else 0x99CBC3B4.toInt()

    fun createPanelContainer(
        title: String,
        onClose: () -> Unit,
    ): Pair<LinearLayout, LinearLayout> {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), borderStroke)
            }
            elevation = dp(14).toFloat()
        }

        // Architectural grab rail
        val railHolder = LinearLayout(context).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 0, 0, dp(6))
        }
        railHolder.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(3))
            background = GradientDrawable().apply {
                setColor(if (isDark) 0xFF313949.toInt() else 0xFFCBC3B4.toInt())
                cornerRadius = dp(2).toFloat()
            }
        })
        root.addView(railHolder)

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        header.addView(TextView(context).apply {
            text = title
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(iconActionButton(OverlayActionIcon.CLOSE, "Close panel", onClose))
        root.addView(header)

        val maxBodyH = (context.resources.displayMetrics.heightPixels * 0.58f).roundToInt().coerceAtLeast(dp(220))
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

    private fun iconActionButton(
        icon: OverlayActionIcon,
        desc: String,
        onClick: () -> Unit,
    ): ImageView = ImageView(context).apply {
        val sz = dp(30)
        layoutParams = LinearLayout.LayoutParams(sz, sz)
        setPadding(dp(6), dp(6), dp(6), dp(6))
        contentDescription = desc
        setImageDrawable(PenBoxIconFactory.createActionDrawable(context, icon, textSecondary, sizeDp = 18))
        background = GradientDrawable().apply {
            setColor(cardColor)
            cornerRadius = dp(10).toFloat()
            setStroke(dp(1), cardBorder)
        }
        setOnClickListener { onClick() }
    }

    fun sectionLabel(text: String): TextView = TextView(context).apply {
        this.text = text.uppercase()
        setTextColor(textSecondary)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        letterSpacing = 0.06f
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, dp(10), 0, dp(5))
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
        highlightTerracotta: Boolean = false,
        onClick: () -> Unit,
    ): TextView {
        val activeFill = if (highlightTerracotta) accentTerracotta else chipActiveBg
        return TextView(context).apply {
            text = label
            setTextColor(if (selected) Color.WHITE else textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(11), dp(7), dp(11), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6); bottomMargin = dp(2) }
            background = GradientDrawable().apply {
                setColor(if (selected) activeFill else cardColor)
                cornerRadius = dp(11).toFloat()
                if (!selected) setStroke(dp(1), cardBorder)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun penNibCaseCard(
        style: PenStyle,
        label: String,
        activeColor: Int,
        selected: Boolean,
        onClick: () -> Unit,
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(7), dp(8), dp(7))
            layoutParams = LinearLayout.LayoutParams(dp(66), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(7)
            }
            background = GradientDrawable().apply {
                setColor(if (selected) (if (isDark) 0x331C4ED8 else 0x1A1C4ED8) else cardColor)
                cornerRadius = dp(13).toFloat()
                setStroke(dp(if (selected) 2 else 1), if (selected) accentCobalt else cardBorder)
            }
            addView(ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(32))
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageDrawable(
                    PenBoxIconFactory.createPenStyleNibDrawable(
                        context = context,
                        penStyle = style,
                        inkColor = activeColor,
                        isDark = isDark,
                        sizeDp = 30
                    )
                )
            })
            addView(TextView(context).apply {
                text = label
                setTextColor(if (selected) accentCobalt else textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(0, dp(4), 0, 0)
            })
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
                setStroke(dp(if (selected) 3 else 1), if (selected) accentCobalt else cardBorder)
            }
            setOnClickListener { onClick() }
        }
    }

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
            setPadding(0, dp(6), 0, dp(2))
        }
        header.addView(TextView(context).apply {
            text = label.uppercase()
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            letterSpacing = 0.05f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val valueTv = TextView(context).apply {
            text = "${currentDp.roundToInt()} dp"
            setTextColor(accentCobalt)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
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
            setPadding(0, dp(6), 0, dp(2))
        }
        header.addView(TextView(context).apply {
            text = label.uppercase()
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            letterSpacing = 0.05f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val pctNow = (currentOpacity * 100f).roundToInt().coerceIn(minPct, maxPct)
        val valueTv = TextView(context).apply {
            text = "$pctNow%"
            setTextColor(accentCobalt)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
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
            setPadding(0, dp(8), 0, dp(5))
        }
        titleRow.addView(TextView(context).apply {
            text = "COLORS & MIXER"
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            letterSpacing = 0.06f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val previewDot = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(currentColor)
                setStroke(dp(1), cardBorder)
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

        val spectrum = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(8)
            ).apply { topMargin = dp(6); bottomMargin = dp(3) }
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
        sliderRow("Light", 90, ((bri - 0.1f) * 100f).roundToInt()) { p, u ->
            bri = (0.1f + p / 100f).coerceIn(0.1f, 1f)
            updateMixedColor(u)
        }

        if (onPinCustomColor != null) {
            val (pinScroll, pinRow) = chipRow()
            pinRow.addView(chip("+ Pin Color to Bar", false) {
                onPinCustomColor(currentColor)
            })
            container.addView(pinScroll)
        }
    }

    fun buildPenPopup(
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
            PenStyle.FOUNTAIN -> "Fountain Pen Studio"
            PenStyle.CALLIGRAPHY -> "Calligraphy Nib Studio"
            PenStyle.PENCIL -> "Graphite Pencil Studio"
            PenStyle.BRUSH -> "Ink Brush Studio"
            PenStyle.NORMAL -> "Pen & Nib Studio"
        }
        val (root, body) = createPanelContainer(titleName, onClose)

        // Live sinuous stroke preview at the top
        val livePreview = PenBoxIconFactory.LiveStrokePreviewView(
            context = context,
            isDark = isDark,
            initWidthDp = activeWidthDp,
            initColor = activeColor,
            initOpacity = activeOpacity,
            initPattern = activePattern,
            initStyle = activeStyle
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46)
            ).apply { bottomMargin = dp(4) }
        }
        body.addView(livePreview)

        body.addView(sectionLabel("Pen & Pencil Case"))
        val (caseScroll, caseRow) = chipRow()
        val styleLabels = listOf(
            PenStyle.NORMAL to "Ballpoint",
            PenStyle.PENCIL to "Pencil",
            PenStyle.FOUNTAIN to "Fountain",
            PenStyle.CALLIGRAPHY to "Chisel",
            PenStyle.BRUSH to "Brush",
        )
        styleLabels.forEach { (st, lbl) ->
            caseRow.addView(
                penNibCaseCard(
                    style = st,
                    label = lbl,
                    activeColor = activeColor,
                    selected = activeStyle == st,
                    onClick = { onSelectStyle(st) }
                )
            )
        }
        body.addView(caseScroll)

        body.addView(sectionLabel("Stroke Pattern & Assist"))
        val (patScroll, patRow) = chipRow()
        LinePattern.entries.forEach { pat ->
            patRow.addView(chip(pat.name.lowercase().replaceFirstChar { it.uppercase() }, activePattern == pat) {
                onSelectPattern(pat)
            })
        }
        patRow.addView(chip(if (autoCorrectEnabled) "Auto-Text: ON" else "Auto-Text", autoCorrectEnabled) {
            onToggleAutoCorrect()
        })
        patRow.addView(chip(if (angleSnap15) "15° Snap: ON" else "15° Snap", angleSnap15) {
            onToggleAngleSnap15()
        })
        body.addView(patScroll)

        addThicknessControl(
            container = body,
            label = "Tip Thickness (1–48 dp)",
            minDp = 1,
            maxDp = 48,
            currentDp = activeWidthDp,
            presets = listOf(2f to "Fine", 5f to "Medium", 10f to "Bold", 18f to "Brush", 28f to "Poster"),
            onLiveChange = { w ->
                livePreview.update(widthDp = w)
                onLiveWidth(w)
            },
            onCommitted = onSelectWidth
        )

        addOpacityControl(
            container = body,
            label = "Ink Opacity",
            minPct = 15,
            maxPct = 100,
            currentOpacity = activeOpacity,
            onLiveChange = { op ->
                livePreview.update(opacity = op)
                onLiveOpacity(op)
            },
            onCommitted = onSelectOpacity
        )

        addUnlimitedColorBlock(
            container = body,
            activeColor = activeColor,
            palette = palette,
            onLiveColor = { c ->
                livePreview.update(colorArgb = c)
                onLiveColor(c)
            },
            onSelectColor = { c ->
                livePreview.update(colorArgb = c)
                onSelectColor(c)
            },
            onPinCustomColor = onPinCustomColor,
            extraActions = { row ->
                row.addView(chip("Cycle Set", false) { onRefreshPalette() })
                row.addView(chip("+ Save Set", false) { onSavePalette() })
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

        body.addView(sectionLabel("Saved Pens (${myPens.size})"))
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

        val livePreview = PenBoxIconFactory.LiveStrokePreviewView(
            context = context,
            isDark = isDark,
            initWidthDp = activeWidthDp,
            initColor = activeColor,
            initOpacity = activeOpacity,
            initPattern = LinePattern.SOLID,
            initStyle = PenStyle.CALLIGRAPHY
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46)
            ).apply { bottomMargin = dp(4) }
        }
        body.addView(livePreview)

        addOpacityControl(
            container = body,
            label = "Highlighter Transparency",
            minPct = 15,
            maxPct = 85,
            currentOpacity = activeOpacity,
            onLiveChange = { op ->
                livePreview.update(opacity = op)
                onLiveOpacity(op)
            },
            onCommitted = onOpacity
        )

        addThicknessControl(
            container = body,
            label = "Chisel Tip Size",
            minDp = 4,
            maxDp = 56,
            currentDp = activeWidthDp,
            presets = listOf(6f to "Narrow", 12f to "Wide", 20f to "Broad", 32f to "Banner"),
            onLiveChange = { w ->
                livePreview.update(widthDp = w)
                onLiveWidth(w)
            },
            onCommitted = onWidth
        )

        addUnlimitedColorBlock(
            container = body,
            activeColor = activeColor,
            palette = palette,
            onLiveColor = { c ->
                livePreview.update(colorArgb = c)
                onLiveColor(c)
            },
            onSelectColor = { c ->
                livePreview.update(colorArgb = c)
                onColor(c)
            },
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
        val (root, body) = createPanelContainer("Geometry & Shapes", onClose)

        body.addView(sectionLabel("Select Shape"))
        val (sScroll, sRow) = chipRow()
        listOf(
            OverlayTool.LINE to "Line",
            OverlayTool.ARROW to "Arrow",
            OverlayTool.RECT to "Rectangle",
            OverlayTool.CIRCLE to "Circle",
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
        val (root, body) = createPanelContainer("Laser Pointer", onClose)

        body.addView(sectionLabel("Trail Style"))
        val (mScroll, mRow) = chipRow()
        mRow.addView(chip("Single Beam", activeLaserMode == LaserMode.SINGLE_COLOR, highlightTerracotta = true) {
            onSelectLaserMode(LaserMode.SINGLE_COLOR)
        })
        mRow.addView(chip("Spectrum Trail", activeLaserMode == LaserMode.RAINBOW) {
            onSelectLaserMode(LaserMode.RAINBOW)
        })
        body.addView(mScroll)

        addThicknessControl(
            container = body,
            label = "Beam Size",
            minDp = 3,
            maxDp = 32,
            currentDp = activeWidthDp,
            presets = listOf(4f to "Fine", 8f to "Beam", 14f to "Broad"),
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
        val (root, body) = createPanelContainer("Stamps (${customStickers.size})", onClose)
        val (topScroll, topRow) = chipRow()
        topRow.addView(chip("+ Add Custom Stamp", true) { onAddCustomSticker() })
        body.addView(topScroll)

        body.addView(sectionLabel("Tap Stamp to Place"))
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
        val (root, body) = createPanelContainer("Handwriting Auto-Text", onClose)

        val (toggleScroll, toggleRow) = chipRow()
        toggleRow.addView(chip(if (autoCorrectEnabled) "Auto-Text: ON" else "Auto-Text: OFF", autoCorrectEnabled) {
            onToggleAutoCorrect()
        })
        toggleRow.addView(chip("Convert Recent Ink", false) {
            onConvertRecentInkNow()
        })
        body.addView(toggleScroll)

        body.addView(sectionLabel("Recognition Language"))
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

        body.addView(sectionLabel("Quick Tools (${customActions.size})"))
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
                row.addView(chip(act.shortLabel, isSelected) { onExecuteAction(act) })
            }
            body.addView(scroll)
        }

        body.addView(sectionLabel("Quick Colors & Menu Edit"))
        val (cScroll, cRow) = chipRow()
        quickColors.forEach { argb ->
            cRow.addView(colorSwatch(argb, argb == activeColor) { onSelectColor(argb) })
        }
        cRow.addView(chip(if (isCustomizing) "Done" else "Edit Tools", isCustomizing) { onToggleCustomizeMode() })
        if (onOpenFloatingButtonCustomizer != null) {
            cRow.addView(chip("Button Types", false) { onOpenFloatingButtonCustomizer() })
        }
        body.addView(cScroll)

        if (isCustomizing) {
            body.addView(sectionLabel("Tap Action to Toggle (18 Available)"))
            StylusQuickMenuAction.entries.chunked(3).forEach { chunk ->
                val (scroll, row) = chipRow()
                chunk.forEach { act ->
                    row.addView(chip(act.shortLabel, act in customActions) {
                        onToggleCustomAction(act)
                    })
                }
                body.addView(scroll)
            }
            val (rScroll, rRow) = chipRow()
            rRow.addView(chip("Reset Default", false) { onResetCustomMenu() })
            body.addView(rScroll)
        } else if (myPens.isNotEmpty()) {
            body.addView(sectionLabel("Saved Pens (${myPens.size})"))
            val (r2Scroll, r2Row) = chipRow()
            r2Row.addView(chip("Auto-Text", autoCorrectEnabled) { onToggleAutoCorrect() })
            myPens.take(10).forEach { p ->
                r2Row.addView(chip(p.name, false) { onApplyPreset(p) })
            }
            body.addView(r2Scroll)
        }
        return root
    }

    fun buildPaperPopup(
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
        val (root, body) = createPanelContainer("Paper Sheet & Ruler", onClose)
        body.addView(sectionLabel("Background Sheet"))
        val (pScroll, pRow) = chipRow()
        OverlayPaperStyle.entries.forEach { paper ->
            val label = paper.name.lowercase().replace("_", " ").replaceFirstChar { it.uppercase() }
            pRow.addView(chip(label, activePaper == paper) { onSelectPaper(paper) })
        }
        body.addView(pScroll)

        body.addView(sectionLabel("Paper Tone"))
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
                selected = rulerVisible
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
        capRow.addView(chip("Full Screen", true) { onCaptureScreen() })
        capRow.addView(chip("Crop Region", true) { onCaptureRegionCrop() })
        capRow.addView(chip("Paper Shot", false) { onCapturePaper() })
        body.addView(capScroll)

        body.addView(sectionLabel("Recorder & Slides ($slideCount)"))
        val (recScroll, recRow) = chipRow()
        recRow.addView(
            chip(
                if (isRecording) "Stop Recording" else "Record + Mic",
                selected = isRecording,
                highlightTerracotta = true
            ) { onToggleRecording() }
        )
        recRow.addView(
            chip("Export $slideCount Slides PDF", false) { onExportAllSlidesPdf() }
        )
        body.addView(recScroll)

        body.addView(sectionLabel("Vault ($captureCount Shots • $recordingCount Videos)"))
        val (vaultScroll, vaultRow) = chipRow()
        vaultRow.addView(chip("Open Vault", false) { onOpenCaptureVault() })
        vaultRow.addView(chip("Paper Color", false) { onOpenPaperColors() })
        body.addView(vaultScroll)

        body.addView(sectionLabel("Export • Slide ${slideIndex + 1}/$slideCount"))
        val (sysScroll, sysRow) = chipRow()
        sysRow.addView(chip("Hide Bar 3.5s", false) { onHideBarForScreenshot() })
        sysRow.addView(chip("Save PNG", false) { onSaveToPhotos() })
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
        val (root, body) = createPanelContainer("Eraser Studio", onClose)

        body.addView(sectionLabel("Eraser Mode"))
        val (eScroll, eRow) = chipRow()
        eRow.addView(chip("Pixel", activeMode == EraserMode.PIXEL) { onSelectMode(EraserMode.PIXEL) })
        eRow.addView(chip("Stroke", activeMode == EraserMode.STROKE) { onSelectMode(EraserMode.STROKE) })
        eRow.addView(chip("Clear All", false, highlightTerracotta = true) { onSelectMode(EraserMode.CLEAR_ALL) })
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

        body.addView(sectionLabel("History"))
        val (hScroll, hRow) = chipRow()
        hRow.addView(chip("Undo", false) { onUndo() })
        hRow.addView(chip("Redo", false) { onRedo() })
        body.addView(hScroll)
        return root
    }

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
        spotlightRadiusDp: Float = 110f,
        onSelectSpotlightRadius: (Float) -> Unit = {},
    ): LinearLayout {
        val (root, body) = createPanelContainer("Atelier Floating Hub", onClose)

        body.addView(sectionLabel("Controls (${floatingButtonStyle.displayName})"))
        val (topScroll, topRow) = chipRow()
        topRow.addView(
            chip(
                if (isHandPassThrough) "Screen Mode (Tap to Draw)" else "Draw Mode (Tap for Screen)",
                selected = !isHandPassThrough
            ) { onToggleHandPassThrough() }
        )
        topRow.addView(chip("Expand Bar", false) { onExpandFullBar() })
        topRow.addView(chip("Customize Button", true) { onOpenFloatingCustomizer() })
        body.addView(topScroll)

        body.addView(sectionLabel("Slides (${slideIndex + 1}/$slideCount) • Capture"))
        val (slideScroll, slideRow) = chipRow()
        slideRow.addView(chip("Prev", false) { onPrevSlide() })
        slideRow.addView(chip("${slideIndex + 1}/$slideCount", true) {})
        slideRow.addView(chip("Next", false) { onNextSlide() })
        slideRow.addView(chip("+ Slide", false) { onAddSlide() })
        slideRow.addView(chip("Crop", false) { onOpenCropCapture() })
        slideRow.addView(
            chip(if (isRecording) "Stop Rec" else "Record", isRecording, highlightTerracotta = true) { onToggleRecording() }
        )
        slideRow.addView(chip("Slides PDF", false) { onExportSlidesPdf() })
        body.addView(slideScroll)

        body.addView(sectionLabel("Ink Color, Size & History"))
        val (colScroll, colRow) = chipRow()
        palette.forEach { argb ->
            colRow.addView(colorSwatch(argb, argb == activeColor) { onSelectColor(argb) })
        }
        colRow.addView(chip("Mixer", false) { onOpenPenColorMixer() })
        body.addView(colScroll)

        val (histScroll, histRow) = chipRow()
        listOf(3f to "0.5 Fine", 6f to "0.7 Med", 11f to "1.2 Bold", 18f to "Heavy").forEach { (w, lbl) ->
            histRow.addView(chip(lbl, abs(activeWidthDp - w) < 1.8f) { onSelectWidth(w) })
        }
        histRow.addView(chip("Undo", false) { onUndo() })
        histRow.addView(chip("Redo", false) { onRedo() })
        histRow.addView(chip("Clear", false) { onClearAll() })
        body.addView(histScroll)

        body.addView(sectionLabel("Instruments"))
        val (caseScroll, caseRow) = chipRow()
        listOf(
            PenStyle.NORMAL to "Ballpoint",
            PenStyle.PENCIL to "Pencil",
            PenStyle.FOUNTAIN to "Fountain",
            PenStyle.CALLIGRAPHY to "Chisel",
            PenStyle.BRUSH to "Brush",
        ).forEach { (st, lbl) ->
            caseRow.addView(
                penNibCaseCard(
                    style = st,
                    label = lbl,
                    activeColor = activeColor,
                    selected = !isHandPassThrough && activeTool == OverlayTool.PEN && activePenStyle == st,
                    onClick = { onSelectToolWithOptions(OverlayTool.PEN, st) }
                )
            )
        }
        body.addView(caseScroll)

        val toolRows = listOf(
            listOf(
                Triple("Highlighter", !isHandPassThrough && activeTool == OverlayTool.HIGHLIGHTER) {
                    onSelectToolWithOptions(OverlayTool.HIGHLIGHTER, null)
                },
                Triple("Eraser", !isHandPassThrough && activeTool == OverlayTool.ERASER) {
                    onSelectToolWithOptions(OverlayTool.ERASER, null)
                },
                Triple("Shapes", !isHandPassThrough && activeTool in setOf(OverlayTool.LINE, OverlayTool.ARROW, OverlayTool.RECT, OverlayTool.CIRCLE)) {
                    onSelectToolWithOptions(OverlayTool.ARROW, null)
                },
                Triple("Laser", !isHandPassThrough && activeTool == OverlayTool.LASER) {
                    onSelectToolWithOptions(OverlayTool.LASER, null)
                }
            ),
            listOf(
                Triple("Text", !isHandPassThrough && activeTool == OverlayTool.TEXT) {
                    onSelectToolWithOptions(OverlayTool.TEXT, null)
                },
                Triple("Stamp", !isHandPassThrough && activeTool == OverlayTool.STICKER) {
                    onSelectToolWithOptions(OverlayTool.STICKER, null)
                },
                Triple("Lasso", !isHandPassThrough && activeTool == OverlayTool.LASSO) {
                    onSelectToolWithOptions(OverlayTool.LASSO, null)
                },
                Triple("Paper", false) { onOpenPaper() },
                Triple("Capture ($captureCount)", true) { onOpenCapture() }
            )
        )
        toolRows.forEach { rowItems ->
            val (tScroll, tRow) = chipRow()
            rowItems.forEach { (lbl, sel, act) ->
                tRow.addView(chip(lbl, sel) { act() })
            }
            body.addView(tScroll)
        }

        body.addView(sectionLabel("Workspace Aids"))
        val (aidScroll, aidRow) = chipRow()
        aidRow.addView(chip("Spotlight", !isHandPassThrough && activeTool == OverlayTool.SPOTLIGHT) {
            onSelectToolWithOptions(OverlayTool.SPOTLIGHT, null)
        })
        aidRow.addView(chip("Ruler", false) { onToggleRuler() })
        aidRow.addView(chip("Auto-Text", autoCorrectEnabled) { onToggleAutoCorrect() })
        aidRow.addView(chip(if (isInkVisible) "Hide Ink" else "Show Ink", !isInkVisible) { onToggleInkVisibility() })
        aidRow.addView(chip("Close Overlay", false, highlightTerracotta = true) { onStopOverlay() })
        body.addView(aidScroll)

        if (!isHandPassThrough && activeTool == OverlayTool.SPOTLIGHT) {
            val (spScroll, spRow) = chipRow()
            listOf(75f to "Spot: Small", 110f to "Spot: Medium", 165f to "Spot: Wide").forEach { (rad, lbl) ->
                spRow.addView(chip(lbl, abs(spotlightRadiusDp - rad) < 15f) { onSelectSpotlightRadius(rad) })
            }
            body.addView(spScroll)
        }

        if (quickActions.isNotEmpty()) {
            val (qScroll, qRow) = chipRow()
            quickActions.forEach { act ->
                qRow.addView(chip(act.shortLabel, false) { onExecuteQuickAction(act) })
            }
            body.addView(qScroll)
        }

        if (myPens.isNotEmpty()) {
            body.addView(sectionLabel("Saved Pens (${myPens.size})"))
            val (pScroll, pRow) = chipRow()
            myPens.forEach { preset ->
                pRow.addView(chip(preset.name, false) { onApplyPreset(preset) })
            }
            body.addView(pScroll)
        }

        return root
    }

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
        autoTuckEdge: Boolean = true,
        onToggleAutoTuckEdge: () -> Unit = {},
    ): LinearLayout {
        val (root, body) = createPanelContainer("Customize Overlay & Button", onClose)

        val (modeScroll, modeRow) = chipRow()
        modeRow.addView(
            chip(
                if (isMinimized) "Floating Button Active (Tap for Bar)" else "Preview Floating Button",
                selected = isMinimized
            ) { onSwitchMinimizedMode(!isMinimized) }
        )
        body.addView(modeScroll)

        body.addView(sectionLabel("1. Floating Button Style"))
        FloatingButtonStyle.entries.chunked(2).forEach { chunk ->
            val (bScroll, bRow) = chipRow()
            chunk.forEach { style ->
                bRow.addView(chip(style.displayName, style == activeButtonStyle) {
                    onSelectButtonStyle(style)
                })
            }
            body.addView(bScroll)
        }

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

        addOpacityControl(
            container = body,
            label = "3. Button Opacity",
            minPct = 35,
            maxPct = 100,
            currentOpacity = buttonOpacity,
            onLiveChange = onLiveOpacity,
            onCommitted = onCommitOpacity
        )

        body.addView(sectionLabel("4. Button Accent Color"))
        val buttonAccents = intArrayOf(
            0xFF1C4ED8.toInt(),
            0xFFD94E34.toInt(),
            0xFF6D5BD0.toInt(),
            0xFF158062.toInt(),
            0xFFD98A1A.toInt(),
            0xFFD93829.toInt(),
            0xFF161A22.toInt(),
            0xFF0E7490.toInt(),
        )
        val (aScroll, aRow) = chipRow()
        buttonAccents.forEach { argb ->
            aRow.addView(colorSwatch(argb, buttonAccentArgb == argb) { onSelectAccentColor(argb) })
        }
        body.addView(aScroll)

        body.addView(sectionLabel("5. Gestures & Labels"))
        val (gScroll, gRow) = chipRow()
        gRow.addView(chip(if (showLabel) "Labels: ON" else "Labels: OFF", showLabel) { onToggleShowLabel() })
        gRow.addView(chip(if (edgeSnap) "Edge Snap: ON" else "Edge Snap: OFF", edgeSnap) { onToggleEdgeSnap() })
        gRow.addView(chip(if (autoTuckEdge) "Auto-Tuck Edge: ON" else "Auto-Tuck Edge: OFF", autoTuckEdge) { onToggleAutoTuckEdge() })
        gRow.addView(chip(if (doubleTapToggle) "2x Tap Draw/App: ON" else "2x Tap: OFF", doubleTapToggle) { onToggleDoubleTap() })
        body.addView(gScroll)

        body.addView(sectionLabel("6. Toolbar Tools (${enabledTools.size}/${ToolbarItemId.entries.size})"))
        val (bulkScroll, bulkRow) = chipRow()
        bulkRow.addView(chip("Enable All 28", enabledTools.size == ToolbarItemId.entries.size) {
            onEnableAllToolbarTools()
        })
        bulkRow.addView(chip("Reset Default", false) { onResetToolbarTools() })
        body.addView(bulkScroll)

        ToolbarItemId.entries.chunked(3).forEach { chunk ->
            val (tScroll, tRow) = chipRow()
            chunk.forEach { item ->
                tRow.addView(chip(item.shortLabel, item in enabledTools) {
                    onToggleToolbarTool(item)
                })
            }
            body.addView(tScroll)
        }

        body.addView(sectionLabel("7. Quick Hub Actions (${quickMenuActions.size}/${StylusQuickMenuAction.entries.size})"))
        StylusQuickMenuAction.entries.chunked(3).forEach { chunk ->
            val (qScroll, qRow) = chipRow()
            chunk.forEach { act ->
                qRow.addView(chip(act.shortLabel, act in quickMenuActions) {
                    onToggleQuickAction(act)
                })
            }
            body.addView(qScroll)
        }
        return root
    }

    fun buildMorePopup(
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
        spotlightRadiusDp: Float = 110f,
        onSelectSpotlightRadius: (Float) -> Unit = {},
    ): LinearLayout {
        val (root, body) = createPanelContainer("Workspace & Overlay Setup", onClose)

        body.addView(sectionLabel("Floating Button & Toolbar"))
        val (custScroll, custRow) = chipRow()
        custRow.addView(chip("Style: ${floatingButtonStyle.displayName}", true) { onOpenFloatingCustomizer() })
        custRow.addView(chip("Tools ($enabledToolsCount/28)", true) { onOpenFloatingCustomizer() })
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
            OverlayTool.SPOTLIGHT to "Spotlight",
        ).forEach { (tool, lbl) ->
            sRow.addView(chip(lbl, activeTool == tool) { onSelectTool(tool) })
        }
        sRow.addView(chip("Auto-Text", autoCorrectEnabled) { onOpenAutoCorrect() })
        sRow.addView(chip("Quick Ring", false) { onOpenShortcutRing() })
        sRow.addView(chip(if (angleSnap15) "15° Snap: ON" else "15° Snap: OFF", angleSnap15) { onToggleSnap15() })
        body.addView(sScroll)

        if (activeTool == OverlayTool.SPOTLIGHT) {
            val (spScroll, spRow) = chipRow()
            listOf(75f to "Spot: Small (75dp)", 110f to "Spot: Medium (110dp)", 165f to "Spot: Wide (165dp)").forEach { (rad, lbl) ->
                spRow.addView(chip(lbl, abs(spotlightRadiusDp - rad) < 15f) { onSelectSpotlightRadius(rad) })
            }
            body.addView(spScroll)
        }

        body.addView(sectionLabel("Laser & Stamps (${customStickers.size})"))
        val (lScroll, lRow) = chipRow()
        lRow.addView(chip("Single Laser", activeTool == OverlayTool.LASER && laserMode == LaserMode.SINGLE_COLOR) {
            onSelectLaser(LaserMode.SINGLE_COLOR)
        })
        lRow.addView(chip("Spectrum Laser", activeTool == OverlayTool.LASER && laserMode == LaserMode.RAINBOW) {
            onSelectLaser(LaserMode.RAINBOW)
        })
        lRow.addView(chip("+ Stamp", false) { onAddCustomSticker() })
        customStickers.forEach { glyph ->
            lRow.addView(chip(glyph, false) { onSelectSticker(glyph) })
        }
        body.addView(lScroll)

        body.addView(sectionLabel("Toolbar Glass & Layout"))
        val (bScroll, bRow) = chipRow()
        bRow.addView(chip("Glass: ${(toolbarOpacity * 100).roundToInt()}%", false) { onCycleOpacity() })
        bRow.addView(chip(if (smartAutoFade) "Auto-Fade: ON" else "Auto-Fade: OFF", smartAutoFade) { onToggleSmartFade() })
        bRow.addView(chip("2-Tool Pill", shrinkTwoTools) { onToggleShrinkTwoTools() })
        bRow.addView(chip("Clear on Hand", clearOnHand) { onToggleClearOnHand() })
        body.addView(bScroll)

        body.addView(sectionLabel("Overlay & Capture"))
        val (aScroll, aRow) = chipRow()
        aRow.addView(chip("Redo", false) { onRedo() })
        aRow.addView(chip("Capture & PDF", true) { onOpenCaptureMenu() })
        aRow.addView(chip("Hide 3.5s", false) { onScreenshotHide() })
        aRow.addView(chip("Timer", false) { onOpenTimer() })
        aRow.addView(chip("Save PNG", false) { onSavePng() })
        aRow.addView(chip("Size: ${toolbarSize.name.first()}", false) { onCycleBarSize() })
        aRow.addView(chip("Dock: ${dockEdge.name}", false) { onCycleDockEdge() })
        aRow.addView(chip("Close", false, highlightTerracotta = true) { onStopOverlay() })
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
