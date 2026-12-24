package com.example.overlay

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.model.EraserMode
import com.example.model.FloatingButtonStyle
import com.example.model.LaserMode
import com.example.model.OverlayPaperStyle
import com.example.model.PenStyle
import com.example.model.ToolbarItemId
import com.example.model.ToolbarSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

internal fun ScreenDrawOverlayService.resolveGlassBackgroundColor(): Int {
    val s = settingsStore.settings.value
    val dark = isDarkUi()
    val alphaByte = (s.toolbarOpacity.coerceIn(0.32f, 0.98f) * 255f).roundToInt()
    return if (dark) Color.argb(alphaByte, 22, 26, 34) else Color.argb(alphaByte, 244, 241, 234)
}

internal fun ScreenDrawOverlayService.applyFloatingBarGlassAppearance() {
    val dark = isDarkUi()
    val pillBg = resolveGlassBackgroundColor()
    val borderCol = if (dark) 0xAA313949.toInt() else 0x99CBC3B4.toInt()
    expandedRow?.background = GradientDrawable().apply {
        setColor(pillBg)
        cornerRadius = dp(18).toFloat()
        setStroke(dp(1), borderCol)
    }
    minimizedPill?.let { rebuildFloatingButtonContent() }
}

internal fun ScreenDrawOverlayService.wakeSmartToolbar() {
    if (isEdgeTucked) {
        untuckFromEdge(reschedule = false)
    }
    controlPill?.animate()?.alpha(1f)?.setDuration(140)?.start()
    scheduleSmartAutoFade()
    scheduleAutoTuck()
}

internal fun ScreenDrawOverlayService.scheduleSmartAutoFade() {
    smartFadeJob?.cancel()
    if (isServiceDestroyed || controlPill == null) return
    val s = settingsStore.settings.value
    if (!s.smartAutoFadeToolbar) {
        controlPill?.alpha = 1f
        return
    }
    smartFadeJob = serviceScope.launch {
        delay(3600L)
        if (activePopupView == null && textInputOverlay == null && !isEdgeTucked) {
            controlPill?.animate()?.alpha(0.46f)?.setDuration(380)?.start()
        }
    }
}

internal fun ScreenDrawOverlayService.scheduleAutoTuck() {
    autoTuckJob?.cancel()
    if (isServiceDestroyed || controlPill == null) return
    val s = settingsStore.settings.value
    if (!s.autoTuckEdgeHandle || (!isMinimized && !isHandPassThrough) || isEdgeTucked) return
    if (activePopupView != null || textInputOverlay != null || cropOverlayView != null) return
    autoTuckJob = serviceScope.launch {
        delay(3800L)
        val latest = settingsStore.settings.value
        if (latest.autoTuckEdgeHandle &&
            (isMinimized || isHandPassThrough) &&
            !isEdgeTucked &&
            activePopupView == null &&
            textInputOverlay == null &&
            cropOverlayView == null
        ) {
            tuckToNearestEdge()
        }
    }
}

internal fun ScreenDrawOverlayService.styleEdgeTuckHandle(leftEdge: Boolean) {
    val handle = edgeTuckHandle ?: return
    val s = settingsStore.settings.value
    val dark = isDarkUi()
    val accent = if (isHandPassThrough) 0xFFD94E34.toInt() else s.floatingButtonAccentArgb
    val r = dp(14).toFloat()
    val radii = if (leftEdge) {
        floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
    } else {
        floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
    }
    handle.background = GradientDrawable().apply {
        setColor(applyAlpha(if (dark) 0xFF161A22.toInt() else 0xFFF4F1EA.toInt(), 0.92f))
        cornerRadii = radii
        setStroke(dp(1), accent)
    }
    edgeTuckChevron?.apply {
        text = if (leftEdge) "›" else "‹"
        setTextColor(accent)
    }
    edgeTuckDot?.background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(if (isHandPassThrough) 0xFFD94E34.toInt() else activeColor)
        setStroke(dp(1), Color.WHITE)
    }
}

internal fun ScreenDrawOverlayService.tuckToNearestEdge() {
    val params = controlParams ?: return
    val pill = controlPill ?: return
    val handle = edgeTuckHandle ?: return
    val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(320)
    preTuckSavedX = params.x
    val currentW = pill.width.takeIf { it > 0 } ?: dp(64)
    tuckedEdgeIsLeft = (params.x + currentW / 2) < (screenW / 2)
    isEdgeTucked = true
    styleEdgeTuckHandle(tuckedEdgeIsLeft)
    expandedRow?.visibility = View.GONE
    minimizedPill?.visibility = View.GONE
    handle.visibility = View.VISIBLE
    val handleW = dp(24)
    params.x = if (tuckedEdgeIsLeft) 0 else max(0, screenW - handleW)
    runCatching { windowManager.updateViewLayout(pill, params) }
    pill.animate()?.alpha(0.80f)?.setDuration(240)?.start()
}

internal fun ScreenDrawOverlayService.untuckFromEdge(reschedule: Boolean = true) {
    if (!isEdgeTucked) return
    val pill = controlPill
    val params = controlParams
    isEdgeTucked = false
    edgeTuckHandle?.visibility = View.GONE
    minimizedPill?.visibility = if (isMinimized) View.VISIBLE else View.GONE
    expandedRow?.visibility = if (isMinimized) View.GONE else View.VISIBLE
    if (pill != null && params != null) {
        val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(320)
        val fallbackX = if (tuckedEdgeIsLeft) dp(8) else max(0, screenW - dp(96))
        params.x = if (preTuckSavedX >= 0) preTuckSavedX.coerceIn(0, max(0, screenW - dp(64))) else fallbackX
        runCatching { windowManager.updateViewLayout(pill, params) }
        pill.animate()?.alpha(1f)?.setDuration(160)?.start()
    }
    if (reschedule) {
        scheduleSmartAutoFade()
        scheduleAutoTuck()
    }
}

internal fun ScreenDrawOverlayService.buildFloatingControlContainer(): LinearLayout {
    val service = this
    val dark = isDarkUi()
    val s = settingsStore.settings.value
    val textCol = if (dark) 0xFFF3F5F8.toInt() else 0xFF141619.toInt()
    val mutedCol = if (dark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt()

    val wrapper = LinearLayout(service).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    val miniContainer = LinearLayout(service).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        elevation = dp(10).toFloat()
        visibility = View.GONE
    }
    minimizedPill = miniContainer
    rebuildFloatingButtonContent()
    wrapper.addView(miniContainer)

    val tuckDot = View(service).apply {
        layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply {
            bottomMargin = dp(4)
        }
    }
    edgeTuckDot = tuckDot
    val tuckChevron = TextView(service).apply {
        text = "›"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
    }
    edgeTuckChevron = tuckChevron
    val tuckHandle = LinearLayout(service).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(dp(24), dp(64))
        elevation = dp(10).toFloat()
        visibility = View.GONE
        contentDescription = "Restore tucked floating toolbar"
        addView(tuckDot)
        addView(tuckChevron)
        setOnClickListener {
            untuckFromEdge()
        }
    }
    edgeTuckHandle = tuckHandle
    styleEdgeTuckHandle(leftEdge = true)
    wrapper.addView(tuckHandle)

    val expanded = LinearLayout(service).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), dp(5), dp(8), dp(5))
        elevation = dp(12).toFloat()
    }

    val grip = ImageView(service).apply {
        layoutParams = LinearLayout.LayoutParams(dp(26), dp(32))
        setPadding(dp(4), dp(6), dp(4), dp(6))
        scaleType = ImageView.ScaleType.FIT_CENTER
        setImageDrawable(PenBoxIconFactory.createActionDrawable(service, OverlayActionIcon.GRIP, mutedCol, 18))
        contentDescription = "Drag floating toolbar"
    }
    attachDragOrClickListener(
        target = grip,
        onClick = {
            wakeSmartToolbar()
            isToolbarLocked = !isToolbarLocked
            showToast(if (isToolbarLocked) "Toolbar position locked" else "Toolbar position unlocked")
        }
    )
    expanded.addView(grip)

    val scrollWidth = resolveToolbarScrollWidthPx(s.toolbarSize)
    val scroll = HorizontalScrollView(service).apply {
        isHorizontalScrollBarEnabled = false
        layoutParams = LinearLayout.LayoutParams(scrollWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
    }
    toolScrollView = scroll
    val row = LinearLayout(service).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    toolRow = row
    populateToolbarButtons(row)
    scroll.addView(row)
    expanded.addView(scroll)

    val eye = ImageView(service).apply {
        layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginStart = dp(4); marginEnd = dp(4) }
        setPadding(dp(5), dp(5), dp(5), dp(5))
        scaleType = ImageView.ScaleType.FIT_CENTER
        setImageDrawable(
            PenBoxIconFactory.createActionDrawable(
                service,
                if (isInkVisible) OverlayActionIcon.EYE_ON else OverlayActionIcon.EYE_OFF,
                textCol,
                18
            )
        )
        contentDescription = "Show or hide overlay ink"
        setOnClickListener {
            wakeSmartToolbar()
            isInkVisible = !isInkVisible
            canvasView?.visibility = if (isInkVisible) View.VISIBLE else View.GONE
            setImageDrawable(
                PenBoxIconFactory.createActionDrawable(
                    service,
                    if (isInkVisible) OverlayActionIcon.EYE_ON else OverlayActionIcon.EYE_OFF,
                    textCol,
                    18
                )
            )
            alpha = if (isInkVisible) 1f else 0.55f
        }
    }
    eyeToggleBtn = eye
    expanded.addView(eye)

    val floatPill = LinearLayout(service).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), dp(5), dp(9), dp(5))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(4) }
        background = GradientDrawable().apply {
            setColor(s.floatingButtonAccentArgb)
            cornerRadius = dp(11).toFloat()
        }
        contentDescription = "Switch to Floating Button Mode"
        addView(ImageView(service).apply {
            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(4) }
            setImageDrawable(PenBoxIconFactory.createActionDrawable(service, OverlayActionIcon.FLOAT_HUB, Color.WHITE, 15))
        })
        addView(TextView(service).apply {
            text = "Float"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
        })
        setOnClickListener { toggleMinimized(true) }
        setOnLongClickListener { v ->
            showFloatingButtonCustomizerPopup(v)
            true
        }
    }
    expanded.addView(floatPill)

    val resizeHandle = ImageView(service).apply {
        layoutParams = LinearLayout.LayoutParams(dp(26), dp(30))
        setPadding(dp(4), dp(6), dp(4), dp(6))
        scaleType = ImageView.ScaleType.FIT_CENTER
        setImageDrawable(PenBoxIconFactory.createActionDrawable(service, OverlayActionIcon.RESIZE, mutedCol, 18))
        contentDescription = "Resize toolbar width"
    }
    attachHorizontalResizeListener(resizeHandle)
    expanded.addView(resizeHandle)

    expandedRow = expanded
    applyFloatingBarGlassAppearance()
    wrapper.addView(expanded)
    refreshToolbarStates()
    return wrapper
}

internal fun ScreenDrawOverlayService.activeToolShortName(): String {
    if (isHandPassThrough) return "Screen"
    return when (activeTool) {
        OverlayTool.PEN -> when (activePenStyle) {
            PenStyle.PENCIL -> "Pencil"
            PenStyle.FOUNTAIN -> "Fountain"
            PenStyle.CALLIGRAPHY -> "Chisel"
            PenStyle.BRUSH -> "Brush"
            else -> "Pen"
        }
        OverlayTool.HIGHLIGHTER -> "Highlight"
        OverlayTool.ERASER -> "Erase"
        OverlayTool.LASSO -> "Lasso"
        OverlayTool.LINE -> "Line"
        OverlayTool.ARROW -> "Arrow"
        OverlayTool.RECT -> "Rect"
        OverlayTool.CIRCLE -> "Circle"
        OverlayTool.LASER -> "Laser"
        OverlayTool.TEXT -> "Text"
        OverlayTool.STICKER -> "Stamp"
        OverlayTool.SPOTLIGHT -> "Focus"
        OverlayTool.HAND -> "Screen"
    }
}

internal fun ScreenDrawOverlayService.activeToolDrawable(
    sizeDp: Int = 22,
    darkSurface: Boolean = true
): android.graphics.drawable.Drawable {
    if (isHandPassThrough) {
        return PenBoxIconFactory.createActionDrawable(this, OverlayActionIcon.HAND, Color.WHITE, sizeDp)
    }
    if (activeTool == OverlayTool.SPOTLIGHT) {
        return PenBoxIconFactory.createActionDrawable(this, OverlayActionIcon.SPOTLIGHT, Color.WHITE, sizeDp)
    }
    val slot = when (activeTool) {
        OverlayTool.HIGHLIGHTER -> PenBoxSlot.HIGHLIGHTER_NIB
        OverlayTool.ERASER -> PenBoxSlot.ERASER_NIB
        OverlayTool.LASSO -> PenBoxSlot.LASSO_NIB
        OverlayTool.LINE, OverlayTool.ARROW, OverlayTool.RECT, OverlayTool.CIRCLE -> PenBoxSlot.SHAPE_PEN_NIB
        OverlayTool.LASER -> PenBoxSlot.LASER_PEN_NIB
        OverlayTool.TEXT -> PenBoxSlot.TEXT_BOX
        else -> PenBoxSlot.PEN_NIB
    }
    return PenBoxIconFactory.createSlotDrawable(
        context = this,
        slot = slot,
        accentColor = activeColor,
        isDark = darkSurface,
        sizeDp = sizeDp,
        penStyle = activePenStyle
    )
}

internal fun ScreenDrawOverlayService.makeInkDotView(sizeDp: Int = 11): View = View(this).apply {
    val px = dp(sizeDp)
    layoutParams = LinearLayout.LayoutParams(px, px).apply { marginEnd = dp(6) }
    background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(if (isHandPassThrough) 0xFFD94E34.toInt() else activeColor)
        setStroke(dp(1), Color.WHITE)
    }
}

internal fun ScreenDrawOverlayService.rebuildFloatingButtonContent() {
    val service = this
    val host = minimizedPill ?: return
    host.removeAllViews()
    val s = settingsStore.settings.value
    val dark = isDarkUi()
    val sizeDp = s.floatingButtonSizeDp.coerceIn(44, 78)
    val scale = sizeDp / 54f
    val btnOpacity = s.floatingButtonOpacity.coerceIn(0.35f, 1.0f)
    val accent = if (isHandPassThrough) 0xFFD94E34.toInt() else s.floatingButtonAccentArgb
    val accentBg = applyAlpha(accent, btnOpacity)
    val glassBg = applyAlpha(if (dark) 0xFF161A22.toInt() else 0xFFF4F1EA.toInt(), btnOpacity)
    val borderGlass = if (dark) 0xAA313949.toInt() else 0x99CBC3B4.toInt()
    val textCol = if (dark) 0xFFF3F5F8.toInt() else 0xFF141619.toInt()
    val showLabel = s.floatingButtonShowLabel
    val toolName = activeToolShortName()
    val doubleTapHandler: (() -> Unit)? = if (s.floatingButtonDoubleTapToggle) {
        {
            toggleHandPassThrough(!isHandPassThrough)
            showToast(if (isHandPassThrough) "Use Screen Mode" else "Draw Mode Active")
        }
    } else null

    host.alpha = 1f
    host.elevation = dp(12).toFloat()

    when (s.floatingButtonStyle) {
        FloatingButtonStyle.SPLIT_CAPSULE -> {
            val padH = (dp(10) * scale).roundToInt().coerceAtLeast(dp(8))
            val padV = (dp(6) * scale).roundToInt().coerceAtLeast(dp(5))
            host.orientation = LinearLayout.HORIZONTAL
            host.setPadding(dp(4), dp(4), dp(4), dp(4))
            host.background = GradientDrawable().apply {
                setColor(glassBg)
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), borderGlass)
            }
            val hubZone = LinearLayout(service).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(padH, padV, padH, padV)
                background = GradientDrawable().apply {
                    setColor(accentBg)
                    cornerRadius = dp(13).toFloat()
                }
                contentDescription = "Open All-In-One Floating Hub"
                addView(makeInkDotView((10 * scale).roundToInt().coerceIn(8, 14)))
                addView(ImageView(context).apply {
                    val iconPx = dp((18 * scale).roundToInt().coerceIn(15, 22))
                    layoutParams = LinearLayout.LayoutParams(iconPx, iconPx).apply {
                        if (showLabel) marginEnd = dp(5)
                    }
                    setImageDrawable(activeToolDrawable(20, darkSurface = true))
                })
                if (showLabel) {
                    addView(TextView(context).apply {
                        text = "Hub"
                        setTextColor(Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, (12f * scale).coerceIn(11f, 15f))
                        typeface = Typeface.DEFAULT_BOLD
                    })
                }
            }
            attachDragOrClickListener(
                target = hubZone,
                onClick = { showFloatingButtonQuickHub(hubZone) },
                onLongClick = { showFloatingButtonCustomizerPopup(hubZone) },
                onDoubleClick = doubleTapHandler
            )
            val modeZone = ImageView(service).apply {
                val iconPx = dp((19 * scale).roundToInt().coerceIn(16, 24))
                layoutParams = LinearLayout.LayoutParams(iconPx + dp(14), iconPx + dp(10))
                setPadding(dp(7), dp(5), dp(7), dp(5))
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageDrawable(
                    PenBoxIconFactory.createActionDrawable(
                        service,
                        if (isHandPassThrough) OverlayActionIcon.HAND else OverlayActionIcon.DRAW,
                        if (isHandPassThrough) 0xFFD94E34.toInt() else textCol,
                        19
                    )
                )
                contentDescription = "Switch Draw and Use Screen mode"
            }
            attachDragOrClickListener(
                target = modeZone,
                onClick = {
                    toggleHandPassThrough(!isHandPassThrough)
                    showToast(if (isHandPassThrough) "Touch Screen Mode" else "Draw Mode")
                },
                onLongClick = { showFloatingButtonCustomizerPopup(modeZone) }
            )
            val expandZone = ImageView(service).apply {
                val iconPx = dp((18 * scale).roundToInt().coerceIn(15, 22))
                layoutParams = LinearLayout.LayoutParams(iconPx + dp(12), iconPx + dp(10))
                setPadding(dp(6), dp(5), dp(6), dp(5))
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageDrawable(PenBoxIconFactory.createActionDrawable(service, OverlayActionIcon.EXPAND, textCol, 18))
                contentDescription = "Expand full toolbar"
            }
            attachDragOrClickListener(
                target = expandZone,
                onClick = { toggleMinimized(false) },
                onLongClick = { showFloatingButtonCustomizerPopup(expandZone) }
            )
            host.addView(hubZone)
            host.addView(modeZone)
            host.addView(expandZone)
        }

        FloatingButtonStyle.GLASS_PILL -> {
            val padH = (dp(10) * scale).roundToInt().coerceAtLeast(dp(8))
            val padV = (dp(7) * scale).roundToInt().coerceAtLeast(dp(5))
            host.orientation = LinearLayout.HORIZONTAL
            host.setPadding(padH, padV, dp(6), padV)
            host.background = GradientDrawable().apply {
                setColor(accentBg)
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), applyAlpha(Color.WHITE, 0.55f))
            }
            val mainTap = LinearLayout(service).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(makeInkDotView((10 * scale).roundToInt().coerceIn(8, 14)))
                addView(ImageView(context).apply {
                    val iconPx = dp((19 * scale).roundToInt().coerceIn(16, 24))
                    layoutParams = LinearLayout.LayoutParams(iconPx, iconPx).apply { marginEnd = dp(6) }
                    setImageDrawable(activeToolDrawable(20, darkSurface = true))
                })
                if (showLabel) {
                    addView(TextView(context).apply {
                        text = toolName
                        setTextColor(Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, (12f * scale).coerceIn(11f, 15f))
                        typeface = Typeface.DEFAULT_BOLD
                        setPadding(0, 0, dp(8), 0)
                    })
                }
                contentDescription = "Tap for Floating Hub, double-tap Draw/Screen, long press to customize"
            }
            attachDragOrClickListener(
                target = mainTap,
                onClick = { showFloatingButtonQuickHub(mainTap) },
                onLongClick = { showFloatingButtonCustomizerPopup(mainTap) },
                onDoubleClick = doubleTapHandler
            )
            val barChip = ImageView(service).apply {
                val iconPx = dp((17 * scale).roundToInt().coerceIn(14, 21))
                layoutParams = LinearLayout.LayoutParams(iconPx + dp(12), iconPx + dp(10))
                setPadding(dp(6), dp(5), dp(6), dp(5))
                setImageDrawable(PenBoxIconFactory.createActionDrawable(service, OverlayActionIcon.EXPAND, Color.WHITE, 17))
                background = GradientDrawable().apply {
                    setColor(0x33FFFFFF)
                    cornerRadius = dp(11).toFloat()
                }
                contentDescription = "Expand Atelier toolbar"
            }
            attachDragOrClickListener(
                target = barChip,
                onClick = { toggleMinimized(false) },
                onLongClick = { showFloatingButtonCustomizerPopup(barChip) }
            )
            host.addView(mainTap)
            host.addView(barChip)
        }

        FloatingButtonStyle.ORB_BUBBLE -> {
            val outerPx = dp(sizeDp)
            val innerInset = dp(4)
            host.orientation = LinearLayout.VERTICAL
            host.gravity = Gravity.CENTER
            host.setPadding(innerInset, innerInset, innerInset, innerInset)
            host.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(applyAlpha(if (dark) 0xFF161A22.toInt() else 0xFFFFFDF9.toInt(), (btnOpacity * 0.90f).coerceAtLeast(0.4f)))
                setStroke(dp(2), accent)
            }
            val core = LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                val corePx = (outerPx - innerInset * 2).coerceAtLeast(dp(36))
                layoutParams = LinearLayout.LayoutParams(corePx, corePx)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(accentBg)
                    setStroke(dp(2), activeColor)
                }
                addView(ImageView(context).apply {
                    val iconPx = dp((21 * scale).roundToInt().coerceIn(18, 28))
                    layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
                    setImageDrawable(activeToolDrawable(22, darkSurface = true))
                })
                if (showLabel) {
                    addView(TextView(context).apply {
                        text = if (isHandPassThrough) "APP" else "INK"
                        setTextColor(0xEEFFFFFF.toInt())
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, (8f * scale).coerceIn(7f, 10.5f))
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                }
                contentDescription = "Assistive Orb: tap for Floating Hub, double-tap Draw/Screen, long-press to customize"
            }
            attachDragOrClickListener(
                target = core,
                onClick = { showFloatingButtonQuickHub(core) },
                onLongClick = { showFloatingButtonCustomizerPopup(core) },
                onDoubleClick = doubleTapHandler
            )
            host.addView(core)
        }

        FloatingButtonStyle.NEON_RING -> {
            val ringPx = dp(sizeDp)
            host.orientation = LinearLayout.VERTICAL
            host.gravity = Gravity.CENTER
            host.setPadding(dp(4), dp(4), dp(4), dp(4))
            host.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(applyAlpha(0xFF0D0F14.toInt(), (btnOpacity * 0.84f).coerceAtLeast(0.4f)))
                setStroke(dp(3), accent)
            }
            val inner = LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                val innerPx = (ringPx - dp(8)).coerceAtLeast(dp(34))
                layoutParams = LinearLayout.LayoutParams(innerPx, innerPx)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(1), applyAlpha(activeColor, 0.9f))
                }
                addView(ImageView(context).apply {
                    val iconPx = dp((20 * scale).roundToInt().coerceIn(16, 26))
                    layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
                    setImageDrawable(activeToolDrawable(20, darkSurface = true))
                })
                if (showLabel) {
                    addView(TextView(context).apply {
                        text = if (isHandPassThrough) "APP" else toolName.take(4).uppercase()
                        setTextColor(Color.WHITE)
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, (8f * scale).coerceIn(7f, 10.5f))
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                }
                contentDescription = "Halo Ring: tap for Floating Hub, long-press to customize"
            }
            attachDragOrClickListener(
                target = inner,
                onClick = { showFloatingButtonQuickHub(inner) },
                onLongClick = { showFloatingButtonCustomizerPopup(inner) },
                onDoubleClick = doubleTapHandler
            )
            host.addView(inner)
        }

        FloatingButtonStyle.EDGE_HANDLE -> {
            host.orientation = LinearLayout.VERTICAL
            host.gravity = Gravity.CENTER
            host.setPadding(dp(7), (dp(10) * scale).roundToInt(), dp(7), (dp(10) * scale).roundToInt())
            host.background = GradientDrawable().apply {
                setColor(accentBg)
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), applyAlpha(Color.WHITE, 0.55f))
            }
            val tab = LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                addView(ImageView(context).apply {
                    val iconPx = dp((16 * scale).roundToInt().coerceIn(14, 20))
                    layoutParams = LinearLayout.LayoutParams(iconPx, iconPx).apply { bottomMargin = dp(4) }
                    setImageDrawable(PenBoxIconFactory.createActionDrawable(service, OverlayActionIcon.GRIP, Color.WHITE, 16))
                })
                addView(ImageView(context).apply {
                    val iconPx = dp((20 * scale).roundToInt().coerceIn(16, 24))
                    layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
                    setImageDrawable(activeToolDrawable(20, darkSurface = true))
                })
                if (showLabel) {
                    addView(TextView(context).apply {
                        text = if (isHandPassThrough) "APP" else "HUB"
                        setTextColor(0xEEFFFFFF.toInt())
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        setPadding(0, dp(3), 0, 0)
                    })
                }
                contentDescription = "Edge Tab: tap for Floating Hub, double-tap Draw/Screen, long-press to customize"
            }
            attachDragOrClickListener(
                target = tab,
                onClick = { showFloatingButtonQuickHub(tab) },
                onLongClick = { showFloatingButtonCustomizerPopup(tab) },
                onDoubleClick = doubleTapHandler
            )
            host.addView(tab)
        }

        FloatingButtonStyle.MINI_DOCK -> {
            val padH = (dp(7) * scale).roundToInt().coerceAtLeast(dp(5))
            val padV = (dp(5) * scale).roundToInt().coerceAtLeast(dp(4))
            host.orientation = LinearLayout.HORIZONTAL
            host.setPadding(dp(5), dp(4), dp(5), dp(4))
            host.background = GradientDrawable().apply {
                setColor(glassBg)
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), borderGlass)
            }
            fun stripIconBtn(
                drawable: android.graphics.drawable.Drawable,
                desc: String,
                highlighted: Boolean = false,
                highlightColor: Int = accentBg,
                click: (View) -> Unit,
                longClick: ((View) -> Unit)? = null,
            ): ImageView {
                val iconPx = dp((18 * scale).roundToInt().coerceIn(16, 22))
                return ImageView(service).apply {
                    setImageDrawable(drawable)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setPadding(padH, padV, padH, padV)
                    layoutParams = LinearLayout.LayoutParams(iconPx + padH * 2, iconPx + padV * 2).apply {
                        marginEnd = dp(4)
                    }
                    background = GradientDrawable().apply {
                        setColor(if (highlighted) highlightColor else if (dark) 0xFF202632.toInt() else 0xFFFFFDF9.toInt())
                        cornerRadius = dp(11).toFloat()
                        if (!highlighted) setStroke(dp(1), borderGlass)
                    }
                    contentDescription = desc
                    attachDragOrClickListener(
                        target = this,
                        onClick = { click(this) },
                        onLongClick = longClick?.let { lc -> { lc(this) } }
                    )
                }
            }
            host.addView(
                stripIconBtn(
                    drawable = PenBoxIconFactory.createSlotDrawable(service, PenBoxSlot.PEN_NIB, activeColor, dark || (!isHandPassThrough && activeTool == OverlayTool.PEN), 20, activePenStyle),
                    desc = "Pen & unlimited colors",
                    highlighted = !isHandPassThrough && activeTool == OverlayTool.PEN,
                    highlightColor = applyAlpha(activeColor, btnOpacity),
                    click = { anchor ->
                        if (isHandPassThrough) toggleHandPassThrough(false)
                        activeTool = OverlayTool.PEN
                        canvasView?.setTool(OverlayTool.PEN)
                        rebuildFloatingButtonContent()
                        showPenPopup(anchor)
                    },
                    longClick = { anchor -> showFloatingButtonCustomizerPopup(anchor) }
                )
            )
            host.addView(
                stripIconBtn(
                    drawable = PenBoxIconFactory.createSlotDrawable(service, PenBoxSlot.ERASER_NIB, activeColor, dark, 20),
                    desc = "Eraser options",
                    highlighted = !isHandPassThrough && activeTool == OverlayTool.ERASER,
                    click = { anchor ->
                        if (isHandPassThrough) toggleHandPassThrough(false)
                        activeTool = OverlayTool.ERASER
                        canvasView?.setTool(OverlayTool.ERASER)
                        rebuildFloatingButtonContent()
                        showEraserPopup(anchor)
                    }
                )
            )
            host.addView(
                stripIconBtn(
                    drawable = PenBoxIconFactory.createActionDrawable(
                        service,
                        if (isHandPassThrough) OverlayActionIcon.HAND else OverlayActionIcon.DRAW,
                        if (isHandPassThrough) Color.WHITE else textCol,
                        18
                    ),
                    desc = "Toggle Draw and Touch Screen mode",
                    highlighted = isHandPassThrough,
                    highlightColor = applyAlpha(0xFFD94E34.toInt(), btnOpacity),
                    click = {
                        toggleHandPassThrough(!isHandPassThrough)
                        showToast(if (isHandPassThrough) "Use Screen Mode" else "Draw Mode")
                    }
                )
            )
            host.addView(
                stripIconBtn(
                    drawable = PenBoxIconFactory.createActionDrawable(service, OverlayActionIcon.CAPTURE, textCol, 18),
                    desc = "Capture Screen or Paper & PDF",
                    click = { anchor -> showCapturePopup(anchor) }
                )
            )
            host.addView(
                stripIconBtn(
                    drawable = PenBoxIconFactory.createActionDrawable(service, OverlayActionIcon.FLOAT_HUB, Color.WHITE, 18),
                    desc = "Open All-In-One Floating Hub",
                    highlighted = true,
                    click = { anchor -> showFloatingButtonQuickHub(anchor) },
                    longClick = { anchor -> showFloatingButtonCustomizerPopup(anchor) }
                )
            )
            host.addView(
                stripIconBtn(
                    drawable = PenBoxIconFactory.createActionDrawable(service, OverlayActionIcon.EXPAND, textCol, 18),
                    desc = "Expand full bar",
                    click = { toggleMinimized(false) }
                )
            )
        }
    }
    controlPill?.let { pill ->
        controlParams?.let { params -> runCatching { windowManager.updateViewLayout(pill, params) } }
    }
}

internal fun ScreenDrawOverlayService.populateToolbarButtons(row: LinearLayout) {
    row.removeAllViews()
    toolbarButtons.clear()
    penBoxButtons.clear()
    val s = settingsStore.settings.value
    val dark = isDarkUi()

    if (s.penBoxLayoutEnabled && !s.shrinkToolbarToTwoTools) {
        buildAllVisiblePenBoxRow(row, dark)
        return
    }

    val itemsToShow = if (s.shrinkToolbarToTwoTools) {
        listOf(ToolbarItemId.HAND, ToolbarItemId.PEN, ToolbarItemId.MORE)
    } else {
        s.toolbarOrder
    }
    itemsToShow.forEach { itemId ->
        val btn = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(7), dp(10), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(5) }
            setOnClickListener { view -> onToolbarItemClicked(itemId, view) }
            setOnLongClickListener { view ->
                onToolbarItemClicked(itemId, view)
                true
            }
        }
        toolbarButtons[itemId] = btn
        row.addView(btn)
    }
    if (!s.shrinkToolbarToTwoTools) {
        row.addView(buildAddToolChip(dark))
    }
}

internal fun ScreenDrawOverlayService.buildAddToolChip(dark: Boolean): TextView = TextView(this).apply {
    text = "+ Tools"
    setTextColor(Color.WHITE)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
    typeface = Typeface.DEFAULT_BOLD
    setPadding(dp(10), dp(7), dp(10), dp(7))
    background = GradientDrawable().apply {
        setColor(if (dark) 0xEE2B5BF0.toInt() else 0xEE1C4ED8.toInt())
        cornerRadius = dp(11).toFloat()
    }
    contentDescription = "Add tools and change Floating Button Type"
    setOnClickListener { anchor ->
        wakeSmartToolbar()
        showFloatingButtonCustomizerPopup(anchor)
    }
}

internal fun ScreenDrawOverlayService.buildAllVisiblePenBoxRow(row: LinearLayout, dark: Boolean) {
    val service = this
    fun dividerView(): View = View(service).apply {
        layoutParams = LinearLayout.LayoutParams(dp(1), dp(26)).apply {
            marginStart = dp(4)
            marginEnd = dp(5)
        }
        setBackgroundColor(if (dark) 0x44FFFFFF else 0x3364748B)
    }

    val s = settingsStore.settings.value

    // Quick Hand pass-through + Undo / Redo right on the Pen Box
    listOf(ToolbarItemId.HAND, ToolbarItemId.UNDO, ToolbarItemId.REDO).forEach { id ->
        val btn = TextView(service).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(3) }
            setOnClickListener { view -> onToolbarItemClicked(id, view) }
        }
        toolbarButtons[id] = btn
        row.addView(btn)
    }
    row.addView(dividerView())

    // All-visible Pen Box Nibs: Star Favorites, [T], Pen, Highlighter, Pink Eraser, Lasso, Shape Pen, Laser Pen
    val slots = listOf(
        PenBoxSlot.FAVORITES to "Open Pen Box Favorites & My Pens",
        PenBoxSlot.TEXT_BOX to "Text annotation tool",
        PenBoxSlot.PEN_NIB to "Pen tool (tap again for nibs, unlimited colors & thickness)",
        PenBoxSlot.HIGHLIGHTER_NIB to "Highlighter tool (tap again for opacity & color)",
        PenBoxSlot.ERASER_NIB to "Eraser tool (tap again for Pixel/Stroke/Size/Clear)",
        PenBoxSlot.LASSO_NIB to "Lasso selection tool",
        PenBoxSlot.SHAPE_PEN_NIB to "Shape pen (tap again for Line/Arrow/Rect/Circle & color)",
        PenBoxSlot.LASER_PEN_NIB to "Laser pointer trail tool (tap again for color/rainbow)",
    )
    slots.forEach { (slot, desc) ->
        val iv = ImageView(service).apply {
            contentDescription = desc
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(36)).apply {
                marginEnd = dp(3)
            }
            setOnClickListener { view -> onPenBoxSlotClicked(slot, view) }
            setOnLongClickListener { view ->
                when (slot) {
                    PenBoxSlot.PEN_NIB -> showPenPopup(view)
                    PenBoxSlot.HIGHLIGHTER_NIB -> showHighlighterPopup(view)
                    PenBoxSlot.ERASER_NIB -> showEraserPopup(view)
                    PenBoxSlot.SHAPE_PEN_NIB -> showShapePopup(view)
                    PenBoxSlot.LASER_PEN_NIB -> showLaserPopup(view)
                    else -> showFloatingButtonQuickHub(view)
                }
                true
            }
        }
        penBoxButtons[slot] = iv
        row.addView(iv)
    }

    row.addView(dividerView())

    // Direct 2x5 Color Swatch Grid + Palette Mixer
    val tenColors = (inkPalette.toList() + listOf(0xFF141619.toInt(), 0xFF6D5BD0.toInt())).take(10)
    val gridCol = LinearLayout(service).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(4) }
    }
    for (r in 0..1) {
        val line = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { if (r == 0) bottomMargin = dp(3) }
        }
        for (c in 0..4) {
            val color = tenColors[r * 5 + c]
            val isSelected = color == activeColor
            val swatch = View(service).apply {
                contentDescription = "Select ink color"
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply {
                    if (c < 4) marginEnd = dp(3)
                }
                background = GradientDrawable().apply {
                    setColor(color)
                    cornerRadius = dp(5).toFloat()
                    setStroke(
                        dp(if (isSelected) 2 else 1),
                        if (isSelected) (if (dark) 0xFF6B98FF.toInt() else 0xFF1C4ED8.toInt())
                        else (if (dark) 0x77313949 else 0x88CBC3B4.toInt())
                    )
                }
                setOnClickListener {
                    wakeSmartToolbar()
                    if (isHandPassThrough) toggleHandPassThrough(false)
                    activeColor = color
                    canvasView?.setStrokeColor(color)
                    rebuildFloatingButtonContent()
                    toolRow?.let { populateToolbarButtons(it) }
                    refreshToolbarStates()
                }
            }
            line.addView(swatch)
        }
        gridCol.addView(line)
    }
    row.addView(gridCol)

    // Palette star button beside swatches
    val paletteStar = TextView(service).apply {
        text = "★ Mix"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (dark) 0xFF6B98FF.toInt() else 0xFF1C4ED8.toInt())
        setPadding(dp(7), dp(5), dp(7), dp(5))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(2) }
        background = GradientDrawable().apply {
            setColor(if (dark) 0x336B98FF else 0x1A1C4ED8)
            cornerRadius = dp(10).toFloat()
        }
        contentDescription = "Open Pen Box palettes, custom colors & nib styles"
        setOnClickListener { anchor ->
            wakeSmartToolbar()
            if (activePopupView != null) dismissAllPopups() else showPenPopup(anchor)
        }
    }
    row.addView(paletteStar)

    row.addView(dividerView())

    // Direct Brush Thickness Dots (0.5 / 0.7 / 1.2)
    val thicknessSpecs = listOf(
        Triple("0.5", 2.2f, 3f),
        Triple("0.7", 3.6f, 6f),
        Triple("1.2", 5.2f, 11f),
    )
    thicknessSpecs.forEach { (label, dotR, widthDp) ->
        val selected = abs(activeWidthDp - widthDp) < 1.8f
        val dotView = PenBoxIconFactory.buildThicknessDotButton(
            context = service,
            label = label,
            dotRadiusDp = dotR,
            selected = selected,
            isDark = dark,
            onClick = {
                wakeSmartToolbar()
                if (isHandPassThrough) toggleHandPassThrough(false)
                activeWidthDp = widthDp
                canvasView?.setStrokeWidthDp(widthDp)
                toolRow?.let { populateToolbarButtons(it) }
                refreshToolbarStates()
            }
        )
        row.addView(dotView)
    }

    row.addView(dividerView())

    // Honor all extra user-enabled tools from s.toolbarOrder so adding tools in Personalize or Overlay ALWAYS renders them!
    val alreadyShownInPenBox = setOf(
        ToolbarItemId.HAND, ToolbarItemId.UNDO, ToolbarItemId.REDO,
        ToolbarItemId.PEN, ToolbarItemId.HIGHLIGHTER, ToolbarItemId.ERASER,
        ToolbarItemId.LASSO, ToolbarItemId.LASER, ToolbarItemId.TEXT,
        ToolbarItemId.AUTO_CORRECT, ToolbarItemId.SCREENSHOT, ToolbarItemId.PAPER, ToolbarItemId.MORE
    )
    val customAddedTools = s.toolbarOrder.filter { it !in alreadyShownInPenBox }
    val rightExtras = (listOf(ToolbarItemId.AUTO_CORRECT, ToolbarItemId.SCREENSHOT, ToolbarItemId.PAPER) +
        customAddedTools + ToolbarItemId.MORE).distinct()

    rightExtras.forEach { id ->
        val btn = TextView(service).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(9), dp(7), dp(9), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(4) }
            setOnClickListener { view -> onToolbarItemClicked(id, view) }
        }
        toolbarButtons[id] = btn
        row.addView(btn)
    }
    row.addView(buildAddToolChip(dark))
}

internal fun ScreenDrawOverlayService.onPenBoxSlotClicked(slot: PenBoxSlot, anchorView: View) {
    wakeSmartToolbar()
    when (slot) {
        PenBoxSlot.FAVORITES -> if (activePopupView != null) dismissAllPopups() else showPenPopup(anchorView)
        PenBoxSlot.TEXT_BOX -> onToolbarItemClicked(ToolbarItemId.TEXT, anchorView)
        PenBoxSlot.PEN_NIB -> onToolbarItemClicked(ToolbarItemId.PEN, anchorView)
        PenBoxSlot.HIGHLIGHTER_NIB -> onToolbarItemClicked(ToolbarItemId.HIGHLIGHTER, anchorView)
        PenBoxSlot.ERASER_NIB -> onToolbarItemClicked(ToolbarItemId.ERASER, anchorView)
        PenBoxSlot.LASSO_NIB -> onToolbarItemClicked(ToolbarItemId.LASSO, anchorView)
        PenBoxSlot.SHAPE_PEN_NIB -> {
            if (isHandPassThrough) toggleHandPassThrough(false)
            val shapeTools = setOf(OverlayTool.LINE, OverlayTool.ARROW, OverlayTool.RECT, OverlayTool.CIRCLE)
            if (activeTool in shapeTools && activePopupView == null) {
                showShapePopup(anchorView)
            } else {
                dismissAllPopups()
                val shapeToActivate = if (activeTool in shapeTools) activeTool else OverlayTool.ARROW
                selectDrawingTool(shapeToActivate)
                showShapePopup(anchorView)
            }
        }
        PenBoxSlot.LASER_PEN_NIB -> onToolbarItemClicked(ToolbarItemId.LASER, anchorView)
    }
    refreshToolbarStates()
}

internal fun ScreenDrawOverlayService.selectDrawingTool(tool: OverlayTool) {
    if (isHandPassThrough) toggleHandPassThrough(false)
    dismissAllPopups()
    activeTool = tool
    canvasView?.setTool(tool)
}

internal fun ScreenDrawOverlayService.onToolbarItemClicked(itemId: ToolbarItemId, anchorView: View? = null) {
    wakeSmartToolbar()
    lastAnchorView = anchorView
    when (itemId) {
        ToolbarItemId.HAND -> toggleHandPassThrough(!isHandPassThrough)
        ToolbarItemId.PEN -> {
            if (isHandPassThrough) toggleHandPassThrough(false)
            if (activeTool == OverlayTool.PEN && activePopupView == null) {
                showPenPopup(anchorView)
            } else {
                dismissAllPopups()
                activeTool = OverlayTool.PEN
                canvasView?.setTool(OverlayTool.PEN)
            }
        }
        ToolbarItemId.HIGHLIGHTER -> {
            if (isHandPassThrough) toggleHandPassThrough(false)
            if (activeTool == OverlayTool.HIGHLIGHTER && activePopupView == null) {
                showHighlighterPopup(anchorView)
            } else {
                dismissAllPopups()
                activeTool = OverlayTool.HIGHLIGHTER
                canvasView?.setTool(OverlayTool.HIGHLIGHTER)
            }
        }
        ToolbarItemId.PAPER -> {
            if (activePopupView != null) dismissAllPopups() else showPaperPopup(anchorView)
        }
        ToolbarItemId.ERASER -> {
            if (isHandPassThrough) toggleHandPassThrough(false)
            if (activeTool == OverlayTool.ERASER && activePopupView == null) {
                showEraserPopup(anchorView)
            } else {
                dismissAllPopups()
                activeTool = OverlayTool.ERASER
                canvasView?.setEraserMode(activeEraserMode)
                canvasView?.setTool(OverlayTool.ERASER)
            }
        }
        ToolbarItemId.UNDO -> canvasView?.undoLastStroke()
        ToolbarItemId.REDO -> canvasView?.redoLastStroke()
        ToolbarItemId.MORE -> if (activePopupView != null) dismissAllPopups() else showMorePopup(anchorView)
        ToolbarItemId.FOUNTAIN -> {
            val alreadyActive = activeTool == OverlayTool.PEN && activePenStyle == PenStyle.FOUNTAIN
            activePenStyle = PenStyle.FOUNTAIN
            canvasView?.setPenStyle(PenStyle.FOUNTAIN)
            if (alreadyActive && activePopupView == null) {
                showPenPopup(anchorView)
            } else {
                selectDrawingTool(OverlayTool.PEN)
            }
        }
        ToolbarItemId.CALLIGRAPHY -> {
            val alreadyActive = activeTool == OverlayTool.PEN && activePenStyle == PenStyle.CALLIGRAPHY
            activePenStyle = PenStyle.CALLIGRAPHY
            canvasView?.setPenStyle(PenStyle.CALLIGRAPHY)
            if (alreadyActive && activePopupView == null) {
                showPenPopup(anchorView)
            } else {
                selectDrawingTool(OverlayTool.PEN)
            }
        }
        ToolbarItemId.PENCIL -> {
            val alreadyActive = activeTool == OverlayTool.PEN && activePenStyle == PenStyle.PENCIL
            activePenStyle = PenStyle.PENCIL
            canvasView?.setPenStyle(PenStyle.PENCIL)
            if (alreadyActive && activePopupView == null) {
                showPenPopup(anchorView)
            } else {
                selectDrawingTool(OverlayTool.PEN)
            }
        }
        ToolbarItemId.LASER -> {
            val alreadyActive = activeTool == OverlayTool.LASER && activeLaserMode == LaserMode.SINGLE_COLOR
            activeLaserMode = LaserMode.SINGLE_COLOR
            canvasView?.setLaserMode(LaserMode.SINGLE_COLOR)
            if (alreadyActive && activePopupView == null) {
                showLaserPopup(anchorView)
            } else {
                selectDrawingTool(OverlayTool.LASER)
            }
        }
        ToolbarItemId.RAINBOW_LASER -> {
            val alreadyActive = activeTool == OverlayTool.LASER && activeLaserMode == LaserMode.RAINBOW
            activeLaserMode = LaserMode.RAINBOW
            canvasView?.setLaserMode(LaserMode.RAINBOW)
            if (alreadyActive && activePopupView == null) {
                showLaserPopup(anchorView)
            } else {
                selectDrawingTool(OverlayTool.LASER)
            }
        }
        ToolbarItemId.LASSO -> selectDrawingTool(OverlayTool.LASSO)
        ToolbarItemId.LINE -> {
            if (activeTool == OverlayTool.LINE && activePopupView == null) showShapePopup(anchorView)
            else selectDrawingTool(OverlayTool.LINE)
        }
        ToolbarItemId.ARROW, ToolbarItemId.DOUBLE_ARROW -> {
            if (activeTool == OverlayTool.ARROW && activePopupView == null) showShapePopup(anchorView)
            else selectDrawingTool(OverlayTool.ARROW)
        }
        ToolbarItemId.RECT -> {
            if (activeTool == OverlayTool.RECT && activePopupView == null) showShapePopup(anchorView)
            else selectDrawingTool(OverlayTool.RECT)
        }
        ToolbarItemId.CIRCLE -> {
            if (activeTool == OverlayTool.CIRCLE && activePopupView == null) showShapePopup(anchorView)
            else selectDrawingTool(OverlayTool.CIRCLE)
        }
        ToolbarItemId.TEXT -> selectDrawingTool(OverlayTool.TEXT)
        ToolbarItemId.STICKERS -> {
            if (activeTool == OverlayTool.STICKER && activePopupView == null) {
                showStickerPopup(anchorView)
            } else {
                selectDrawingTool(OverlayTool.STICKER)
                showStickerPopup(anchorView)
            }
        }
        ToolbarItemId.PIXEL_ERASER -> {
            val alreadyActive = activeTool == OverlayTool.ERASER && activeEraserMode == EraserMode.PIXEL
            activeEraserMode = EraserMode.PIXEL
            canvasView?.setEraserMode(EraserMode.PIXEL)
            if (alreadyActive && activePopupView == null) showEraserPopup(anchorView)
            else selectDrawingTool(OverlayTool.ERASER)
        }
        ToolbarItemId.CLEAR_ALL -> canvasView?.clearStrokes()
        ToolbarItemId.RULER -> {
            canvasView?.toggleRuler()
        }
        ToolbarItemId.AUTO_CORRECT -> showAutoCorrectPopup(anchorView)
        ToolbarItemId.PALETTE -> showPenPopup(anchorView)
        ToolbarItemId.HIDE_INK -> {
            isInkVisible = !isInkVisible
            canvasView?.visibility = if (isInkVisible) View.VISIBLE else View.GONE
        }
        ToolbarItemId.SCREENSHOT -> showCapturePopup(anchorView)
    }
    refreshToolbarStates()
}

internal fun ScreenDrawOverlayService.refreshToolbarStates() {
    val dark = isDarkUi()
    val glassChipAlpha = if (dark) 0xCC else 0xE6
    val inactiveBg = if (dark) Color.argb(glassChipAlpha, 32, 38, 50) else Color.argb(glassChipAlpha, 255, 253, 249)
    val inactiveBorder = if (dark) 0xFF313949.toInt() else 0xFFD9D2C4.toInt()
    val inactiveText = if (dark) 0xFFF3F5F8.toInt() else 0xFF141619.toInt()
    val activeBg = 0xEE1C4ED8.toInt()
    val handBg = 0xEED94E34.toInt()

    toolbarButtons.forEach { (id, btn) ->
        val (label, selected, useHandAccent) = when (id) {
            ToolbarItemId.HAND -> Triple(if (isHandPassThrough) "Screen" else "Hand", isHandPassThrough, isHandPassThrough)
            ToolbarItemId.PEN -> Triple(if (autoCorrectPenEnabled) "Pen•A" else "Pen", !isHandPassThrough && activeTool == OverlayTool.PEN, false)
            ToolbarItemId.HIGHLIGHTER -> Triple("Highlight", !isHandPassThrough && activeTool == OverlayTool.HIGHLIGHTER, false)
            ToolbarItemId.PAPER -> Triple("Paper", activePaperStyle != OverlayPaperStyle.TRANSPARENT, false)
            ToolbarItemId.ERASER -> Triple("Erase", !isHandPassThrough && activeTool == OverlayTool.ERASER, false)
            ToolbarItemId.UNDO -> Triple("Undo", false, false)
            ToolbarItemId.MORE -> Triple("More", activeTool !in setOf(OverlayTool.PEN, OverlayTool.HIGHLIGHTER, OverlayTool.ERASER), false)
            ToolbarItemId.AUTO_CORRECT -> Triple("Auto-Txt", autoCorrectPenEnabled, false)
            ToolbarItemId.SCREENSHOT -> Triple("Capture", false, false)
            ToolbarItemId.RULER -> Triple("Ruler", canvasView?.rulerVisible == true, false)
            ToolbarItemId.FOUNTAIN -> Triple("Fountain", !isHandPassThrough && activeTool == OverlayTool.PEN && activePenStyle == PenStyle.FOUNTAIN, false)
            ToolbarItemId.CALLIGRAPHY -> Triple("Chisel", !isHandPassThrough && activeTool == OverlayTool.PEN && activePenStyle == PenStyle.CALLIGRAPHY, false)
            ToolbarItemId.PENCIL -> Triple("Pencil", !isHandPassThrough && activeTool == OverlayTool.PEN && activePenStyle == PenStyle.PENCIL, false)
            ToolbarItemId.LASER -> Triple("Laser", !isHandPassThrough && activeTool == OverlayTool.LASER && activeLaserMode == LaserMode.SINGLE_COLOR, false)
            ToolbarItemId.RAINBOW_LASER -> Triple("Rainbow", !isHandPassThrough && activeTool == OverlayTool.LASER && activeLaserMode == LaserMode.RAINBOW, false)
            ToolbarItemId.LASSO -> Triple("Lasso", !isHandPassThrough && activeTool == OverlayTool.LASSO, false)
            ToolbarItemId.LINE -> Triple("Line", !isHandPassThrough && activeTool == OverlayTool.LINE, false)
            ToolbarItemId.ARROW, ToolbarItemId.DOUBLE_ARROW -> Triple("Arrow", !isHandPassThrough && activeTool == OverlayTool.ARROW, false)
            ToolbarItemId.RECT -> Triple("Rect", !isHandPassThrough && activeTool == OverlayTool.RECT, false)
            ToolbarItemId.CIRCLE -> Triple("Circle", !isHandPassThrough && activeTool == OverlayTool.CIRCLE, false)
            ToolbarItemId.TEXT -> Triple("Text", !isHandPassThrough && activeTool == OverlayTool.TEXT, false)
            ToolbarItemId.STICKERS -> Triple("Stamp", !isHandPassThrough && activeTool == OverlayTool.STICKER, false)
            ToolbarItemId.PIXEL_ERASER -> Triple("Pixel", !isHandPassThrough && activeTool == OverlayTool.ERASER && activeEraserMode == EraserMode.PIXEL, false)
            ToolbarItemId.REDO -> Triple("Redo", false, false)
            else -> Triple(id.shortLabel, false, false)
        }
        btn.text = label
        btn.setTextColor(if (selected) Color.WHITE else inactiveText)
        btn.background = GradientDrawable().apply {
            setColor(when {
                useHandAccent -> handBg
                selected -> activeBg
                else -> inactiveBg
            })
            cornerRadius = dp(11).toFloat()
            if (!selected && !useHandAccent) setStroke(dp(1), inactiveBorder)
        }
    }

    val activeBorder = if (dark) 0xFF6B98FF.toInt() else 0xFF1C4ED8.toInt()
    penBoxButtons.forEach { (slot, iv) ->
        val selected = !isHandPassThrough && when (slot) {
            PenBoxSlot.FAVORITES -> false
            PenBoxSlot.TEXT_BOX -> activeTool == OverlayTool.TEXT
            PenBoxSlot.PEN_NIB -> activeTool == OverlayTool.PEN
            PenBoxSlot.HIGHLIGHTER_NIB -> activeTool == OverlayTool.HIGHLIGHTER
            PenBoxSlot.ERASER_NIB -> activeTool == OverlayTool.ERASER
            PenBoxSlot.LASSO_NIB -> activeTool == OverlayTool.LASSO
            PenBoxSlot.SHAPE_PEN_NIB -> activeTool in setOf(OverlayTool.LINE, OverlayTool.ARROW, OverlayTool.RECT, OverlayTool.CIRCLE)
            PenBoxSlot.LASER_PEN_NIB -> activeTool == OverlayTool.LASER
        }
        iv.setImageDrawable(
            PenBoxIconFactory.createSlotDrawable(
                context = this,
                slot = slot,
                accentColor = activeColor,
                isDark = dark,
                sizeDp = 30,
                penStyle = activePenStyle
            )
        )
        iv.translationY = if (selected) -dp(3).toFloat() else 0f
        iv.background = GradientDrawable().apply {
            setColor(if (selected) (if (dark) 0x336B98FF else 0x1E1C4ED8) else Color.TRANSPARENT)
            cornerRadius = dp(10).toFloat()
            if (selected) setStroke(dp(1), activeBorder)
        }
    }
}

internal fun ScreenDrawOverlayService.toggleHandPassThrough(passThrough: Boolean) {
    isHandPassThrough = passThrough
    canvasView?.setPassThrough(passThrough)
    if (passThrough && settingsStore.settings.value.clearOnSwitchToHand) {
        canvasView?.clearStrokes()
    }
    val view = canvasView ?: return
    val params = canvasParams ?: return
    params.flags = if (!isHandPassThrough) {
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
    } else {
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
    }
    runCatching { windowManager.updateViewLayout(view, params) }
    rebuildFloatingButtonContent()
    refreshToolbarStates()
    refreshNotification()
    scheduleAutoTuck()
}

internal fun ScreenDrawOverlayService.toggleMinimized(minimize: Boolean, silent: Boolean = false) {
    if (isEdgeTucked) untuckFromEdge(reschedule = false)
    wakeSmartToolbar()
    isMinimized = minimize
    if (minimize && !silent) dismissAllPopups()
    canvasView?.setFullscreenMode(minimize)
    expandedRow?.visibility = if (minimize) View.GONE else View.VISIBLE
    minimizedPill?.visibility = if (minimize) View.VISIBLE else View.GONE
    edgeTuckHandle?.visibility = View.GONE
    refreshNotification()
    scheduleAutoTuck()
    if (minimize && !silent) {
        showToast("Floating Button • Tap to open Hub, long-press to customize")
    }
}

internal fun ScreenDrawOverlayService.resolveToolbarScrollWidthPx(size: ToolbarSize): Int {
    val maxW = (resources.displayMetrics.widthPixels - dp(152)).coerceAtLeast(dp(130))
    val target = if (customScrollWidthPx > 0) customScrollWidthPx else when (size) {
        ToolbarSize.SMALL -> dp(190)
        ToolbarSize.MEDIUM -> dp(285)
        ToolbarSize.LARGE -> dp(395)
    }
    return target.coerceIn(dp(120), maxW)
}

internal fun ScreenDrawOverlayService.applyToolbarWidth(widthPx: Int) {
    val scroll = toolScrollView ?: return
    val lp = scroll.layoutParams as? LinearLayout.LayoutParams ?: return
    lp.width = widthPx
    scroll.layoutParams = lp
    val pill = controlPill
    val params = controlParams
    if (pill != null && params != null) runCatching { windowManager.updateViewLayout(pill, params) }
}

internal fun ScreenDrawOverlayService.attachDragOrClickListener(
    target: View,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)? = null,
    onDoubleClick: (() -> Unit)? = null,
) {
    var initialX = 0
    var initialY = 0
    var initialTouchX = 0f
    var initialTouchY = 0f
    var moved = false
    var longPressed = false
    val tapHandler = Handler(mainLooper)
    var pendingSingleTap: Runnable? = null
    val longPressRunnable = Runnable {
        if (!moved && onLongClick != null) {
            longPressed = true
            pendingSingleTap?.let { tapHandler.removeCallbacks(it) }
            pendingSingleTap = null
            onLongClick()
        }
    }
    target.setOnTouchListener { _, event ->
        val params = controlParams ?: return@setOnTouchListener false
        val pill = controlPill ?: return@setOnTouchListener false
        wakeSmartToolbar()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                initialX = params.x
                initialY = params.y
                initialTouchX = event.rawX
                initialTouchY = event.rawY
                moved = false
                longPressed = false
                if (onLongClick != null) {
                    tapHandler.postDelayed(
                        longPressRunnable,
                        ViewConfiguration.getLongPressTimeout().toLong()
                    )
                }
                true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - initialTouchX).toInt()
                val dy = (event.rawY - initialTouchY).toInt()
                if (!isToolbarLocked && (abs(dx) > 6 || abs(dy) > 6)) {
                    moved = true
                    tapHandler.removeCallbacks(longPressRunnable)
                    pendingSingleTap?.let { tapHandler.removeCallbacks(it) }
                    pendingSingleTap = null
                    val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(320)
                    val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(320)
                    params.x = (initialX + dx).coerceIn(0, max(0, screenW - dp(48)))
                    params.y = (initialY + dy).coerceIn(0, max(0, screenH - dp(48)))
                    runCatching { windowManager.updateViewLayout(pill, params) }
                }
                true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                tapHandler.removeCallbacks(longPressRunnable)
                if (!moved && !longPressed && event.actionMasked == MotionEvent.ACTION_UP) {
                    if (onDoubleClick != null) {
                        val waiting = pendingSingleTap
                        if (waiting != null) {
                            tapHandler.removeCallbacks(waiting)
                            pendingSingleTap = null
                            onDoubleClick.invoke()
                        } else {
                            val nextTap = Runnable {
                                pendingSingleTap = null
                                onClick?.invoke()
                            }
                            pendingSingleTap = nextTap
                            tapHandler.postDelayed(nextTap, 195L)
                        }
                    } else {
                        onClick?.invoke()
                    }
                } else if (moved) {
                    val s = settingsStore.settings.value
                    val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(320)
                    val snapMargin = if (s.floatingButtonEdgeSnap && isMinimized) {
                        if (params.x + pill.width / 2 < screenW / 2) dp(6)
                        else max(0, screenW - pill.width - dp(6))
                    } else {
                        when {
                            params.x < dp(24) -> dp(6)
                            params.x > screenW - pill.width - dp(24) -> max(0, screenW - pill.width - dp(6))
                            else -> params.x
                        }
                    }
                    params.x = snapMargin
                    runCatching { windowManager.updateViewLayout(pill, params) }
                    overlayPrefs.edit().putInt("pill_x", params.x).putInt("pill_y", params.y).apply()
                }
                true
            }
            else -> false
        }
    }
}

internal fun ScreenDrawOverlayService.attachHorizontalResizeListener(handle: View) {
    var initialWidth = 0
    var initialTouchX = 0f
    handle.setOnTouchListener { _, event ->
        val scroll = toolScrollView ?: return@setOnTouchListener false
        wakeSmartToolbar()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                initialWidth = scroll.width.takeIf { it > 0 } ?: resolveToolbarScrollWidthPx(settingsStore.settings.value.toolbarSize)
                initialTouchX = event.rawX
                true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - initialTouchX).toInt()
                val maxW = (resources.displayMetrics.widthPixels - dp(152)).coerceAtLeast(dp(140))
                customScrollWidthPx = (initialWidth + dx).coerceIn(dp(120), maxW)
                applyToolbarWidth(customScrollWidthPx)
                true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (customScrollWidthPx > 0) overlayPrefs.edit().putInt("bar_custom_w", customScrollWidthPx).apply()
                true
            }
            else -> false
        }
    }
}
