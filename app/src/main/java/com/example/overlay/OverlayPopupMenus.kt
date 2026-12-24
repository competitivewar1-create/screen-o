package com.example.overlay

import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import com.example.model.EraserMode
import com.example.model.OverlayPaperStyle
import com.example.model.SavedPenPreset
import com.example.model.StylusQuickMenuAction
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarSize
import kotlin.math.abs

internal fun ScreenDrawOverlayService.currentPanelBuilder(): OverlayPopupPanelBuilder =
    OverlayPopupPanelBuilder(this, isDarkUi(), settingsStore.settings.value.toolbarOpacity)

internal fun ScreenDrawOverlayService.pinCustomColorToBar(colorArgb: Int) {
    if (!inkPalette.contains(colorArgb)) {
        val next = (listOf(colorArgb) + inkPalette.toList()).distinct().take(10).toIntArray()
        inkPalette = next
    }
    activeColor = colorArgb
    canvasView?.setStrokeColor(colorArgb)
    rebuildFloatingButtonContent()
    toolRow?.let { populateToolbarButtons(it) }
    refreshToolbarStates()
    showToast("Color pinned to toolbar")
}

internal fun ScreenDrawOverlayService.showPenPopup(anchorView: View? = lastAnchorView) {
    lastAnchorView = anchorView
    val builder = currentPanelBuilder()
    val s = settingsStore.settings.value
    val panel = builder.buildPenPopup(
        activeStyle = activePenStyle,
        activePattern = activeLinePattern,
        activeWidthDp = activeWidthDp,
        activeOpacity = inkOpacity,
        activeColor = activeColor,
        palette = inkPalette,
        savedPalettes = s.savedPalettes,
        myPens = s.myPens,
        autoCorrectEnabled = autoCorrectPenEnabled,
        angleSnap15 = angleSnap15,
        onToggleAutoCorrect = {
            autoCorrectPenEnabled = !autoCorrectPenEnabled
            settingsStore.setAutoCorrectHandwriting(autoCorrectPenEnabled)
            refreshToolbarStates()
            showToast(if (autoCorrectPenEnabled) "Auto-Correct Pen ON" else "Auto-Correct Pen OFF")
            showPenPopup(anchorView)
        },
        onToggleAngleSnap15 = {
            angleSnap15 = !angleSnap15
            canvasView?.setAngleSnap15(angleSnap15)
            showPenPopup(anchorView)
        },
        onSelectStyle = { style ->
            activePenStyle = style
            canvasView?.setPenStyle(style)
            refreshToolbarStates()
            showPenPopup(anchorView)
        },
        onSelectPattern = { pat ->
            activeLinePattern = pat
            canvasView?.setLinePattern(pat)
            showPenPopup(anchorView)
        },
        onLiveWidth = { w ->
            activeWidthDp = w
            canvasView?.setStrokeWidthDp(w)
        },
        onSelectWidth = { w ->
            activeWidthDp = w
            canvasView?.setStrokeWidthDp(w)
            showPenPopup(anchorView)
        },
        onLiveOpacity = { op ->
            inkOpacity = op
            canvasView?.setInkOpacity(op)
        },
        onSelectOpacity = { op ->
            inkOpacity = op
            canvasView?.setInkOpacity(op)
        },
        onLiveColor = { c ->
            activeColor = c
            canvasView?.setStrokeColor(c)
        },
        onSelectColor = { c ->
            activeColor = c
            canvasView?.setStrokeColor(c)
            rebuildFloatingButtonContent()
            toolRow?.let { populateToolbarButtons(it) }
            refreshToolbarStates()
            showPenPopup(anchorView)
        },
        onPinCustomColor = { c ->
            pinCustomColorToBar(c)
            showPenPopup(anchorView)
        },
        onRefreshPalette = {
            paletteRefreshCount++
            inkPalette = readyPaletteSets[paletteRefreshCount % readyPaletteSets.size].copyOf()
            activeColor = inkPalette.first()
            canvasView?.setStrokeColor(activeColor)
            toolRow?.let { populateToolbarButtons(it) }
            refreshToolbarStates()
            showPenPopup(anchorView)
        },
        onSavePalette = {
            settingsStore.addColorPalette("Custom ${s.savedPalettes.size + 1}", inkPalette.take(8))
            showToast("Palette saved")
            showPenPopup(anchorView)
        },
        onApplySavedPalette = { pal ->
            val base = pal.colorsArgb + listOf(0xFF141619.toInt(), 0xFFFFFFFF.toInt(), 0xFFD98A1A.toInt())
            inkPalette = base.take(8).toIntArray()
            activeColor = inkPalette.first()
            canvasView?.setStrokeColor(activeColor)
            toolRow?.let { populateToolbarButtons(it) }
            refreshToolbarStates()
            showPenPopup(anchorView)
        },
        onApplyPreset = { preset ->
            activeColor = preset.colorArgb
            activeWidthDp = preset.strokeWidth
            activeLinePattern = preset.linePattern
            activePenStyle = preset.penStyle
            canvasView?.setStrokeColor(activeColor)
            canvasView?.setStrokeWidthDp(activeWidthDp)
            canvasView?.setLinePattern(activeLinePattern)
            canvasView?.setPenStyle(activePenStyle)
            showToast("Applied ${preset.name}")
            dismissAllPopups()
            refreshToolbarStates()
        },
        onSaveCurrentToMyPens = {
            val preset = SavedPenPreset(
                id = "overlay_${System.currentTimeMillis()}",
                name = "${activePenStyle.name.take(3)} ${activeWidthDp.toInt()}dp",
                colorArgb = activeColor,
                penStyle = activePenStyle,
                linePattern = activeLinePattern,
                strokeWidth = activeWidthDp
            )
            settingsStore.addPenPreset(preset)
            showToast("Saved to My Pens")
            showPenPopup(anchorView)
        },
        onClose = { dismissAllPopups() }
    )
    attachPopupPanelNearView(panel, anchorView)
}

internal fun ScreenDrawOverlayService.showAutoCorrectPopup(anchorView: View? = lastAnchorView) {
    lastAnchorView = anchorView
    val builder = currentPanelBuilder()
    val s = settingsStore.settings.value
    val panel = builder.buildAutoCorrectPopup(
        autoCorrectEnabled = autoCorrectPenEnabled,
        selectedLangTag = s.handwritingLanguageTag,
        onToggleAutoCorrect = {
            autoCorrectPenEnabled = !autoCorrectPenEnabled
            settingsStore.setAutoCorrectHandwriting(autoCorrectPenEnabled)
            refreshToolbarStates()
            showAutoCorrectPopup(anchorView)
        },
        onSelectLanguageTag = { tag ->
            settingsStore.setHandwritingLanguageTag(tag)
            showAutoCorrectPopup(anchorView)
        },
        onConvertRecentInkNow = {
            dismissAllPopups()
            runAutoCorrectOnOverlayStrokes(null)
        },
        onClose = { dismissAllPopups() }
    )
    attachPopupPanelNearView(panel, anchorView)
}

internal fun ScreenDrawOverlayService.showFloatingButtonQuickHub(anchorView: View? = minimizedPill) {
    val anchor = anchorView ?: minimizedPill
    lastAnchorView = anchor
    val builder = currentPanelBuilder()
    val s = settingsStore.settings.value
    val panel = builder.buildFloatingHubPopup(
        isHandPassThrough = isHandPassThrough,
        isInkVisible = isInkVisible,
        activeTool = activeTool,
        activePenStyle = activePenStyle,
        activeColor = activeColor,
        activeWidthDp = activeWidthDp,
        autoCorrectEnabled = autoCorrectPenEnabled,
        floatingButtonStyle = s.floatingButtonStyle,
        slideIndex = canvasView?.currentSlideIndex ?: 0,
        slideCount = canvasView?.slideCount ?: 1,
        isRecording = isRecording,
        palette = inkPalette,
        myPens = s.myPens,
        quickActions = s.stylusQuickMenuActions,
        captureCount = captureRepo.captures.value.size,
        onToggleHandPassThrough = {
            toggleHandPassThrough(!isHandPassThrough)
            showFloatingButtonQuickHub(anchor)
        },
        onExpandFullBar = {
            dismissAllPopups()
            toggleMinimized(false)
        },
        onOpenFloatingCustomizer = {
            showFloatingButtonCustomizerPopup(anchor)
        },
        onSelectToolWithOptions = { tool, penStyle ->
            if (isHandPassThrough) toggleHandPassThrough(false)
            if (penStyle != null) {
                activePenStyle = penStyle
                canvasView?.setPenStyle(penStyle)
            }
            activeTool = tool
            canvasView?.setTool(tool)
            rebuildFloatingButtonContent()
            refreshToolbarStates()
            when (tool) {
                OverlayTool.PEN -> showPenPopup(anchor)
                OverlayTool.HIGHLIGHTER -> showHighlighterPopup(anchor)
                OverlayTool.ERASER -> showEraserPopup(anchor)
                OverlayTool.LINE, OverlayTool.ARROW, OverlayTool.RECT, OverlayTool.CIRCLE -> showShapePopup(anchor)
                OverlayTool.LASER -> showLaserPopup(anchor)
                OverlayTool.STICKER -> showStickerPopup(anchor)
                OverlayTool.SPOTLIGHT -> showFloatingButtonQuickHub(anchor)
                else -> dismissAllPopups()
            }
        },
        onOpenPenColorMixer = { showPenPopup(anchor) },
        onSelectColor = { c ->
            if (isHandPassThrough) toggleHandPassThrough(false)
            activeColor = c
            canvasView?.setStrokeColor(c)
            rebuildFloatingButtonContent()
            toolRow?.let { populateToolbarButtons(it) }
            refreshToolbarStates()
            showFloatingButtonQuickHub(anchor)
        },
        onSelectWidth = { w ->
            activeWidthDp = w
            canvasView?.setStrokeWidthDp(w)
            showFloatingButtonQuickHub(anchor)
        },
        onUndo = { canvasView?.undoLastStroke() },
        onRedo = { canvasView?.redoLastStroke() },
        onClearAll = {
            canvasView?.clearStrokes()
            dismissAllPopups()
        },
        onPrevSlide = {
            val view = canvasView ?: return@buildFloatingHubPopup
            view.switchToSlide(view.currentSlideIndex - 1)
            refreshNotification()
            showFloatingButtonQuickHub(anchor)
        },
        onNextSlide = {
            val view = canvasView ?: return@buildFloatingHubPopup
            view.switchToSlide(view.currentSlideIndex + 1)
            refreshNotification()
            showFloatingButtonQuickHub(anchor)
        },
        onAddSlide = {
            val view = canvasView ?: return@buildFloatingHubPopup
            val idx = view.addNewSlide()
            refreshNotification()
            showToast("Slide ${idx + 1}/${view.slideCount}")
            showFloatingButtonQuickHub(anchor)
        },
        onExportSlidesPdf = {
            dismissAllPopups()
            exportAllOverlaySlidesToPdf()
        },
        onToggleRecording = {
            dismissAllPopups()
            toggleLessonRecording()
        },
        onOpenCropCapture = {
            dismissAllPopups()
            startRegionCropCapture()
        },
        onOpenPaper = { showPaperPopup(anchor) },
        onOpenCapture = { showCapturePopup(anchor) },
        onToggleRuler = {
            val vis = canvasView?.toggleRuler() ?: false
            showToast(if (vis) "Ruler shown" else "Ruler hidden")
            dismissAllPopups()
        },
        onToggleAutoCorrect = {
            autoCorrectPenEnabled = !autoCorrectPenEnabled
            settingsStore.setAutoCorrectHandwriting(autoCorrectPenEnabled)
            refreshToolbarStates()
            showFloatingButtonQuickHub(anchor)
        },
        onToggleInkVisibility = {
            isInkVisible = !isInkVisible
            canvasView?.visibility = if (isInkVisible) View.VISIBLE else View.GONE
            showFloatingButtonQuickHub(anchor)
        },
        onApplyPreset = { preset ->
            activeColor = preset.colorArgb
            activeWidthDp = preset.strokeWidth
            activeLinePattern = preset.linePattern
            activePenStyle = preset.penStyle
            canvasView?.setStrokeColor(activeColor)
            canvasView?.setStrokeWidthDp(activeWidthDp)
            canvasView?.setLinePattern(activeLinePattern)
            canvasView?.setPenStyle(activePenStyle)
            selectDrawingTool(OverlayTool.PEN)
            rebuildFloatingButtonContent()
            refreshToolbarStates()
            dismissAllPopups()
        },
        onExecuteQuickAction = { action ->
            when (action) {
                StylusQuickMenuAction.PEN -> selectDrawingTool(OverlayTool.PEN)
                StylusQuickMenuAction.HIGHLIGHTER -> selectDrawingTool(OverlayTool.HIGHLIGHTER)
                StylusQuickMenuAction.ERASER -> selectDrawingTool(OverlayTool.ERASER)
                StylusQuickMenuAction.LASSO -> selectDrawingTool(OverlayTool.LASSO)
                StylusQuickMenuAction.LASER -> selectDrawingTool(OverlayTool.LASER)
                StylusQuickMenuAction.LINE -> selectDrawingTool(OverlayTool.LINE)
                StylusQuickMenuAction.ARROW -> selectDrawingTool(OverlayTool.ARROW)
                StylusQuickMenuAction.RECTANGLE -> selectDrawingTool(OverlayTool.RECT)
                StylusQuickMenuAction.CIRCLE -> selectDrawingTool(OverlayTool.CIRCLE)
                StylusQuickMenuAction.TEXT -> selectDrawingTool(OverlayTool.TEXT)
                StylusQuickMenuAction.STICKER -> selectDrawingTool(OverlayTool.STICKER)
                StylusQuickMenuAction.PAN -> toggleHandPassThrough(true)
                StylusQuickMenuAction.UNDO -> canvasView?.undoLastStroke()
                StylusQuickMenuAction.REDO -> canvasView?.redoLastStroke()
                StylusQuickMenuAction.TOGGLE_FULLSCREEN -> toggleMinimized(!isMinimized)
                StylusQuickMenuAction.RULER -> canvasView?.toggleRuler()
                StylusQuickMenuAction.AUTO_CORRECT -> {
                    autoCorrectPenEnabled = !autoCorrectPenEnabled
                    settingsStore.setAutoCorrectHandwriting(autoCorrectPenEnabled)
                }
                StylusQuickMenuAction.CLEAR -> canvasView?.clearStrokes()
            }
            rebuildFloatingButtonContent()
            refreshToolbarStates()
            dismissAllPopups()
        },
        onStopOverlay = {
            dismissAllPopups()
            stopSelf()
        },
        onClose = { dismissAllPopups() },
        spotlightRadiusDp = canvasView?.getSpotlightRadiusDp() ?: spotlightRadiusDp,
        onSelectSpotlightRadius = { rad ->
            spotlightRadiusDp = rad
            canvasView?.setSpotlightRadiusDp(rad)
            showFloatingButtonQuickHub(anchor)
        }
    )
    attachPopupPanelNearView(panel, anchor)
}

internal fun ScreenDrawOverlayService.showFloatingButtonCustomizerPopup(anchorView: View? = lastAnchorView) {
    val anchor = anchorView ?: minimizedPill
    lastAnchorView = anchor
    val builder = currentPanelBuilder()
    val s = settingsStore.settings.value
    val panel = builder.buildFloatingButtonCustomizePopup(
        activeButtonStyle = s.floatingButtonStyle,
        buttonSizeDp = s.floatingButtonSizeDp,
        buttonOpacity = s.floatingButtonOpacity,
        buttonAccentArgb = s.floatingButtonAccentArgb,
        showLabel = s.floatingButtonShowLabel,
        edgeSnap = s.floatingButtonEdgeSnap,
        doubleTapToggle = s.floatingButtonDoubleTapToggle,
        isMinimized = isMinimized,
        enabledTools = s.toolbarOrder,
        quickMenuActions = s.stylusQuickMenuActions,
        onSelectButtonStyle = { style ->
            settingsStore.setFloatingButtonStyle(style)
            if (!isMinimized) {
                toggleMinimized(true, silent = true)
            }
            rebuildFloatingButtonContent()
            val liveAnchor = if (isMinimized) (minimizedPill ?: anchor) else anchor
            showToast("Applied ${style.displayName}")
            showFloatingButtonCustomizerPopup(liveAnchor)
        },
        onLiveSizeDp = { sz ->
            settingsStore.setFloatingButtonSizeDp(sz)
            if (!isMinimized) toggleMinimized(true, silent = true)
            rebuildFloatingButtonContent()
        },
        onCommitSizeDp = { sz ->
            settingsStore.setFloatingButtonSizeDp(sz)
            rebuildFloatingButtonContent()
            showFloatingButtonCustomizerPopup(if (isMinimized) (minimizedPill ?: anchor) else anchor)
        },
        onLiveOpacity = { op ->
            settingsStore.setFloatingButtonOpacity(op)
            if (!isMinimized) toggleMinimized(true, silent = true)
            rebuildFloatingButtonContent()
        },
        onCommitOpacity = { op ->
            settingsStore.setFloatingButtonOpacity(op)
            rebuildFloatingButtonContent()
        },
        onSelectAccentColor = { argb ->
            settingsStore.setFloatingButtonAccentArgb(argb)
            if (!isMinimized) toggleMinimized(true, silent = true)
            rebuildFloatingButtonContent()
            toolRow?.let { populateToolbarButtons(it) }
            showFloatingButtonCustomizerPopup(if (isMinimized) (minimizedPill ?: anchor) else anchor)
        },
        onToggleShowLabel = {
            settingsStore.setFloatingButtonShowLabel(!settingsStore.settings.value.floatingButtonShowLabel)
            rebuildFloatingButtonContent()
            showFloatingButtonCustomizerPopup(if (isMinimized) (minimizedPill ?: anchor) else anchor)
        },
        onToggleEdgeSnap = {
            settingsStore.setFloatingButtonEdgeSnap(!settingsStore.settings.value.floatingButtonEdgeSnap)
            showFloatingButtonCustomizerPopup(if (isMinimized) (minimizedPill ?: anchor) else anchor)
        },
        onToggleDoubleTap = {
            settingsStore.setFloatingButtonDoubleTapToggle(!settingsStore.settings.value.floatingButtonDoubleTapToggle)
            showFloatingButtonCustomizerPopup(if (isMinimized) (minimizedPill ?: anchor) else anchor)
        },
        onSwitchMinimizedMode = { wantMin ->
            toggleMinimized(wantMin, silent = true)
            val nextAnchor = if (wantMin) (minimizedPill ?: anchor) else (controlPill ?: anchor)
            showFloatingButtonCustomizerPopup(nextAnchor)
        },
        onToggleToolbarTool = { item ->
            val ok = settingsStore.toggleToolbarTool(item)
            if (!ok) {
                showToast("Keep at least 2 tools on toolbar")
            } else {
                toolRow?.let { populateToolbarButtons(it) }
                refreshToolbarStates()
            }
            showFloatingButtonCustomizerPopup(anchor)
        },
        onEnableAllToolbarTools = {
            settingsStore.enableAllToolbarTools()
            toolRow?.let { populateToolbarButtons(it) }
            refreshToolbarStates()
            showToast("All 28 tools added to floating bar")
            showFloatingButtonCustomizerPopup(anchor)
        },
        onResetToolbarTools = {
            settingsStore.resetToolbarOrder()
            toolRow?.let { populateToolbarButtons(it) }
            refreshToolbarStates()
            showFloatingButtonCustomizerPopup(anchor)
        },
        onToggleQuickAction = { action ->
            val ok = settingsStore.toggleStylusQuickMenuAction(action)
            if (!ok) showToast("Keep at least 3 actions in Quick Menu")
            showFloatingButtonCustomizerPopup(anchor)
        },
        onClose = { dismissAllPopups() },
        autoTuckEdge = s.autoTuckEdgeHandle,
        onToggleAutoTuckEdge = {
            val next = !settingsStore.settings.value.autoTuckEdgeHandle
            settingsStore.setAutoTuckEdgeHandle(next)
            if (!next && isEdgeTucked) untuckFromEdge(reschedule = false) else scheduleAutoTuck()
            showFloatingButtonCustomizerPopup(if (isMinimized) (minimizedPill ?: anchor) else anchor)
        }
    )
    attachPopupPanelNearView(panel, anchor)
}

internal fun ScreenDrawOverlayService.showShortcutRingPopup(
    anchorX: Float? = null,
    anchorY: Float? = null,
    isCustomizing: Boolean = false,
) {
    val builder = currentPanelBuilder()
    val currentSettings = settingsStore.settings.value
    val panel = builder.buildShortcutRingPopup(
        activeTool = activeTool,
        activeColor = activeColor,
        autoCorrectEnabled = autoCorrectPenEnabled,
        myPens = currentSettings.myPens,
        customActions = currentSettings.stylusQuickMenuActions,
        quickColors = currentSettings.stylusQuickMenuColors,
        isCustomizing = isCustomizing,
        onExecuteAction = { action ->
            when (action) {
                StylusQuickMenuAction.PEN -> selectDrawingTool(OverlayTool.PEN)
                StylusQuickMenuAction.HIGHLIGHTER -> selectDrawingTool(OverlayTool.HIGHLIGHTER)
                StylusQuickMenuAction.ERASER -> selectDrawingTool(OverlayTool.ERASER)
                StylusQuickMenuAction.LASSO -> selectDrawingTool(OverlayTool.LASSO)
                StylusQuickMenuAction.LASER -> selectDrawingTool(OverlayTool.LASER)
                StylusQuickMenuAction.LINE -> selectDrawingTool(OverlayTool.LINE)
                StylusQuickMenuAction.ARROW -> selectDrawingTool(OverlayTool.ARROW)
                StylusQuickMenuAction.RECTANGLE -> selectDrawingTool(OverlayTool.RECT)
                StylusQuickMenuAction.CIRCLE -> selectDrawingTool(OverlayTool.CIRCLE)
                StylusQuickMenuAction.TEXT -> selectDrawingTool(OverlayTool.TEXT)
                StylusQuickMenuAction.STICKER -> selectDrawingTool(OverlayTool.STICKER)
                StylusQuickMenuAction.PAN -> toggleHandPassThrough(true)
                StylusQuickMenuAction.UNDO -> canvasView?.undoLastStroke()
                StylusQuickMenuAction.REDO -> canvasView?.redoLastStroke()
                StylusQuickMenuAction.TOGGLE_FULLSCREEN -> toggleMinimized(!isMinimized)
                StylusQuickMenuAction.RULER -> {
                    val visible = canvasView?.toggleRuler() ?: false
                    showToast(if (visible) "Ruler shown" else "Ruler hidden")
                }
                StylusQuickMenuAction.AUTO_CORRECT -> {
                    autoCorrectPenEnabled = !autoCorrectPenEnabled
                    settingsStore.setAutoCorrectHandwriting(autoCorrectPenEnabled)
                }
                StylusQuickMenuAction.CLEAR -> canvasView?.clearStrokes()
            }
            refreshToolbarStates()
            dismissAllPopups()
        },
        onSelectColor = { color ->
            activeColor = color
            canvasView?.setStrokeColor(color)
            if (activeTool == OverlayTool.HAND) selectDrawingTool(OverlayTool.PEN)
            rebuildFloatingButtonContent()
            refreshToolbarStates()
            dismissAllPopups()
        },
        onToggleCustomAction = { action ->
            val ok = settingsStore.toggleStylusQuickMenuAction(action)
            if (!ok) showToast("Keep at least 3 actions in Quick Menu")
            showShortcutRingPopup(anchorX, anchorY, isCustomizing = true)
        },
        onResetCustomMenu = {
            settingsStore.resetStylusQuickMenuDefaults()
            showShortcutRingPopup(anchorX, anchorY, isCustomizing = true)
        },
        onToggleCustomizeMode = {
            showShortcutRingPopup(anchorX, anchorY, isCustomizing = !isCustomizing)
        },
        onToggleAutoCorrect = {
            autoCorrectPenEnabled = !autoCorrectPenEnabled
            settingsStore.setAutoCorrectHandwriting(autoCorrectPenEnabled)
            refreshToolbarStates()
            showShortcutRingPopup(anchorX, anchorY, isCustomizing = isCustomizing)
        },
        onApplyPreset = { preset ->
            activeColor = preset.colorArgb
            activeWidthDp = preset.strokeWidth
            activeLinePattern = preset.linePattern
            activePenStyle = preset.penStyle
            canvasView?.setStrokeColor(activeColor)
            canvasView?.setStrokeWidthDp(activeWidthDp)
            canvasView?.setLinePattern(activeLinePattern)
            canvasView?.setPenStyle(activePenStyle)
            selectDrawingTool(OverlayTool.PEN)
            refreshToolbarStates()
            dismissAllPopups()
        },
        onOpenFloatingButtonCustomizer = {
            showFloatingButtonCustomizerPopup(lastAnchorView ?: minimizedPill)
        },
        onClose = { dismissAllPopups() }
    )
    attachPopupPanelAt(panel, anchorX, anchorY)
}

internal fun ScreenDrawOverlayService.showHighlighterPopup(anchorView: View? = lastAnchorView) {
    lastAnchorView = anchorView
    val builder = currentPanelBuilder()
    val panel = builder.buildHighlighterPopup(
        activeOpacity = highlighterOpacity,
        activeWidthDp = activeWidthDp,
        activeColor = activeColor,
        palette = inkPalette,
        onLiveOpacity = { op ->
            highlighterOpacity = op
            canvasView?.setHighlighterOpacity(op)
        },
        onOpacity = { op ->
            highlighterOpacity = op
            canvasView?.setHighlighterOpacity(op)
        },
        onLiveWidth = { w ->
            activeWidthDp = w
            canvasView?.setStrokeWidthDp(w)
        },
        onWidth = { w ->
            activeWidthDp = w
            canvasView?.setStrokeWidthDp(w)
            showHighlighterPopup(anchorView)
        },
        onLiveColor = { c ->
            activeColor = c
            canvasView?.setStrokeColor(c)
        },
        onColor = { c ->
            activeColor = c
            canvasView?.setStrokeColor(c)
            rebuildFloatingButtonContent()
            toolRow?.let { populateToolbarButtons(it) }
            refreshToolbarStates()
            showHighlighterPopup(anchorView)
        },
        onPinCustomColor = { c ->
            pinCustomColorToBar(c)
            showHighlighterPopup(anchorView)
        },
        onClose = { dismissAllPopups() }
    )
    attachPopupPanelNearView(panel, anchorView)
}

internal fun ScreenDrawOverlayService.showShapePopup(anchorView: View? = lastAnchorView) {
    lastAnchorView = anchorView
    val builder = currentPanelBuilder()
    val panel = builder.buildShapePopup(
        activeShape = activeTool,
        activePattern = activeLinePattern,
        activeWidthDp = activeWidthDp,
        activeColor = activeColor,
        angleSnap15 = angleSnap15,
        palette = inkPalette,
        onSelectShape = { tool ->
            if (isHandPassThrough) toggleHandPassThrough(false)
            activeTool = tool
            canvasView?.setTool(tool)
            refreshToolbarStates()
            showShapePopup(anchorView)
        },
        onSelectPattern = { pat ->
            activeLinePattern = pat
            canvasView?.setLinePattern(pat)
            showShapePopup(anchorView)
        },
        onToggleAngleSnap15 = {
            angleSnap15 = !angleSnap15
            canvasView?.setAngleSnap15(angleSnap15)
            showShapePopup(anchorView)
        },
        onLiveWidth = { w ->
            activeWidthDp = w
            canvasView?.setStrokeWidthDp(w)
        },
        onSelectWidth = { w ->
            activeWidthDp = w
            canvasView?.setStrokeWidthDp(w)
            showShapePopup(anchorView)
        },
        onLiveColor = { c ->
            activeColor = c
            canvasView?.setStrokeColor(c)
        },
        onSelectColor = { c ->
            activeColor = c
            canvasView?.setStrokeColor(c)
            rebuildFloatingButtonContent()
            toolRow?.let { populateToolbarButtons(it) }
            refreshToolbarStates()
            showShapePopup(anchorView)
        },
        onPinCustomColor = { c ->
            pinCustomColorToBar(c)
            showShapePopup(anchorView)
        },
        onClose = { dismissAllPopups() }
    )
    attachPopupPanelNearView(panel, anchorView)
}

internal fun ScreenDrawOverlayService.showLaserPopup(anchorView: View? = lastAnchorView) {
    lastAnchorView = anchorView
    val builder = currentPanelBuilder()
    val panel = builder.buildLaserPopup(
        activeLaserMode = activeLaserMode,
        activeWidthDp = activeWidthDp,
        activeColor = activeColor,
        palette = inkPalette,
        onSelectLaserMode = { mode ->
            activeLaserMode = mode
            canvasView?.setLaserMode(mode)
            refreshToolbarStates()
            showLaserPopup(anchorView)
        },
        onLiveWidth = { w ->
            activeWidthDp = w
            canvasView?.setStrokeWidthDp(w)
        },
        onSelectWidth = { w ->
            activeWidthDp = w
            canvasView?.setStrokeWidthDp(w)
            showLaserPopup(anchorView)
        },
        onLiveColor = { c ->
            activeColor = c
            canvasView?.setStrokeColor(c)
        },
        onSelectColor = { c ->
            activeColor = c
            canvasView?.setStrokeColor(c)
            showLaserPopup(anchorView)
        },
        onClose = { dismissAllPopups() }
    )
    attachPopupPanelNearView(panel, anchorView)
}

internal fun ScreenDrawOverlayService.showStickerPopup(anchorView: View? = lastAnchorView) {
    lastAnchorView = anchorView
    val builder = currentPanelBuilder()
    val panel = builder.buildStickerPopup(
        customStickers = settingsStore.settings.value.customStickers,
        onSelectSticker = { glyph ->
            if (isHandPassThrough) toggleHandPassThrough(false)
            activeTool = OverlayTool.STICKER
            canvasView?.setStickerGlyph(glyph)
            canvasView?.setTool(OverlayTool.STICKER)
            refreshToolbarStates()
            dismissAllPopups()
            showToast("Tap screen to stamp $glyph")
        },
        onAddCustomSticker = { showAddStickerPopup() },
        onClose = { dismissAllPopups() }
    )
    attachPopupPanelNearView(panel, anchorView)
}

internal fun ScreenDrawOverlayService.showPaperPopup(anchorView: View? = lastAnchorView) {
    lastAnchorView = anchorView
    val builder = currentPanelBuilder()
    val s = settingsStore.settings.value
    val panel = builder.buildPaperPopup(
        activePaper = activePaperStyle,
        activePaperColorArgb = s.overlayPaperColorArgb,
        activePaperOpacity = s.overlayPaperAlpha,
        rulerVisible = canvasView?.rulerVisible == true,
        onSelectPaper = { paper ->
            activePaperStyle = paper
            canvasView?.setPaperStyle(paper)
            refreshToolbarStates()
            showPaperPopup(anchorView)
        },
        onSelectPaperColor = { colorArgb ->
            settingsStore.setOverlayPaperColorArgb(colorArgb)
            if (activePaperStyle == OverlayPaperStyle.TRANSPARENT) {
                activePaperStyle = OverlayPaperStyle.BLANK
                canvasView?.setPaperStyle(OverlayPaperStyle.BLANK)
            }
            canvasView?.setPaperColor(colorArgb)
            refreshToolbarStates()
            showPaperPopup(anchorView)
        },
        onSelectPaperOpacity = { opacity ->
            settingsStore.setOverlayPaperAlpha(opacity)
            if (activePaperStyle == OverlayPaperStyle.TRANSPARENT) {
                activePaperStyle = OverlayPaperStyle.BLANK
                canvasView?.setPaperStyle(OverlayPaperStyle.BLANK)
            }
            canvasView?.setPaperOpacity(opacity)
            refreshToolbarStates()
        },
        onToggleRuler = {
            canvasView?.toggleRuler()
            showPaperPopup(anchorView)
        },
        onClose = { dismissAllPopups() }
    )
    attachPopupPanelNearView(panel, anchorView)
}

internal fun ScreenDrawOverlayService.showCapturePopup(anchorView: View? = lastAnchorView) {
    lastAnchorView = anchorView
    val builder = currentPanelBuilder()
    val panel = builder.buildCapturePopup(
        captureCount = captureRepo.captures.value.size,
        recordingCount = captureRepo.recordings.value.size,
        isRecording = isRecording,
        slideIndex = canvasView?.currentSlideIndex ?: 0,
        slideCount = canvasView?.slideCount ?: 1,
        onCaptureScreen = {
            dismissAllPopups()
            requestScreenCaptureToVault()
        },
        onCaptureRegionCrop = {
            dismissAllPopups()
            startRegionCropCapture()
        },
        onCapturePaper = {
            dismissAllPopups()
            capturePaperToVault()
        },
        onExportAllSlidesPdf = {
            dismissAllPopups()
            exportAllOverlaySlidesToPdf()
        },
        onToggleRecording = {
            dismissAllPopups()
            toggleLessonRecording()
        },
        onHideBarForScreenshot = { triggerScreenshotHideMode() },
        onOpenPaperColors = { showPaperPopup(anchorView) },
        onOpenCaptureVault = {
            dismissAllPopups()
            openCaptureVaultInApp()
        },
        onSaveToPhotos = {
            saveOverlayPng()
            dismissAllPopups()
        },
        onClose = { dismissAllPopups() }
    )
    attachPopupPanelNearView(panel, anchorView)
}

internal fun ScreenDrawOverlayService.showEraserPopup(anchorView: View? = lastAnchorView) {
    lastAnchorView = anchorView
    val builder = currentPanelBuilder()
    val panel = builder.buildEraserPopup(
        activeMode = activeEraserMode,
        activeWidthDp = activeWidthDp,
        onSelectMode = { mode ->
            activeEraserMode = if (mode == EraserMode.CLEAR_ALL) EraserMode.STROKE else mode
            canvasView?.setEraserMode(mode)
            refreshToolbarStates()
            dismissAllPopups()
        },
        onLiveWidth = { w ->
            activeWidthDp = w
            canvasView?.setStrokeWidthDp(w)
        },
        onSelectWidth = { w ->
            activeWidthDp = w
            canvasView?.setStrokeWidthDp(w)
            showEraserPopup(anchorView)
        },
        onUndo = { canvasView?.undoLastStroke() },
        onRedo = { canvasView?.redoLastStroke() },
        onClose = { dismissAllPopups() }
    )
    attachPopupPanelNearView(panel, anchorView)
}

internal fun ScreenDrawOverlayService.showMorePopup(anchorView: View? = lastAnchorView) {
    lastAnchorView = anchorView
    val builder = currentPanelBuilder()
    val s = settingsStore.settings.value
    val panel = builder.buildMorePopup(
        activeTool = activeTool,
        laserMode = activeLaserMode,
        angleSnap15 = angleSnap15,
        autoCorrectEnabled = autoCorrectPenEnabled,
        toolbarOpacity = s.toolbarOpacity,
        smartAutoFade = s.smartAutoFadeToolbar,
        shrinkTwoTools = s.shrinkToolbarToTwoTools,
        clearOnHand = s.clearOnSwitchToHand,
        toolbarSize = s.toolbarSize,
        dockEdge = s.toolbarDockEdge,
        floatingButtonStyle = s.floatingButtonStyle,
        enabledToolsCount = s.toolbarOrder.size,
        customStickers = s.customStickers,
        onSelectTool = { t ->
            selectDrawingTool(t)
            rebuildFloatingButtonContent()
            refreshToolbarStates()
            if (t == OverlayTool.SPOTLIGHT) {
                showMorePopup(anchorView)
            }
        },
        onSelectLaser = { mode ->
            if (isHandPassThrough) toggleHandPassThrough(false)
            activeTool = OverlayTool.LASER
            activeLaserMode = mode
            canvasView?.setLaserMode(mode)
            canvasView?.setTool(OverlayTool.LASER)
            refreshToolbarStates()
            dismissAllPopups()
        },
        onSelectSticker = { glyph ->
            if (isHandPassThrough) toggleHandPassThrough(false)
            activeTool = OverlayTool.STICKER
            canvasView?.setStickerGlyph(glyph)
            canvasView?.setTool(OverlayTool.STICKER)
            refreshToolbarStates()
            dismissAllPopups()
            showToast("Tap screen to stamp $glyph")
        },
        onAddCustomSticker = { showAddStickerPopup() },
        onToggleSnap15 = {
            angleSnap15 = !angleSnap15
            canvasView?.setAngleSnap15(angleSnap15)
            showMorePopup(anchorView)
        },
        onOpenAutoCorrect = { showAutoCorrectPopup(anchorView) },
        onOpenShortcutRing = { showFloatingButtonQuickHub(anchorView) },
        onOpenFloatingCustomizer = { showFloatingButtonCustomizerPopup(anchorView) },
        onRedo = { canvasView?.redoLastStroke(); dismissAllPopups() },
        onOpenCaptureMenu = { showCapturePopup(anchorView) },
        onScreenshotHide = { triggerScreenshotHideMode() },
        onOpenTimer = {
            dismissAllPopups()
            toggleTimerOverlay()
        },
        onSavePng = { saveOverlayPng(); dismissAllPopups() },
        onCycleOpacity = {
            val levels = listOf(0.45f, 0.65f, 0.78f, 0.94f)
            val next = levels.firstOrNull { it > s.toolbarOpacity + 0.05f } ?: levels.first()
            settingsStore.setToolbarOpacity(next)
            applyFloatingBarGlassAppearance()
            showMorePopup(anchorView)
        },
        onToggleSmartFade = {
            settingsStore.setSmartAutoFadeToolbar(!s.smartAutoFadeToolbar)
            scheduleSmartAutoFade()
            showMorePopup(anchorView)
        },
        onToggleShrinkTwoTools = {
            settingsStore.setShrinkToolbarToTwoTools(!s.shrinkToolbarToTwoTools)
            toolRow?.let { populateToolbarButtons(it) }
            refreshToolbarStates()
            showMorePopup(anchorView)
        },
        onToggleClearOnHand = {
            settingsStore.setClearOnSwitchToHand(!s.clearOnSwitchToHand)
            showMorePopup(anchorView)
        },
        onCycleBarSize = {
            val all = ToolbarSize.entries
            val next = all[(all.indexOf(s.toolbarSize) + 1) % all.size]
            settingsStore.setToolbarSize(next)
            customScrollWidthPx = -1
            applyToolbarWidth(resolveToolbarScrollWidthPx(next))
            showMorePopup(anchorView)
        },
        onCycleDockEdge = {
            val all = ToolbarDockEdge.entries
            val next = all[(all.indexOf(s.toolbarDockEdge) + 1) % all.size]
            settingsStore.setToolbarDockEdge(next)
            val pos = computeDockedPosition(next)
            controlParams?.let { params ->
                params.x = pos.first
                params.y = pos.second
                controlPill?.let { runCatching { windowManager.updateViewLayout(it, params) } }
            }
            showMorePopup(anchorView)
        },
        onStopOverlay = { stopSelf() },
        onClose = { dismissAllPopups() },
        spotlightRadiusDp = canvasView?.getSpotlightRadiusDp() ?: spotlightRadiusDp,
        onSelectSpotlightRadius = { rad ->
            spotlightRadiusDp = rad
            canvasView?.setSpotlightRadiusDp(rad)
            showMorePopup(anchorView)
        }
    )
    attachPopupPanelNearView(panel, anchorView)
}

internal fun ScreenDrawOverlayService.attachPopupPanel(panel: LinearLayout) {
    attachPopupPanelAt(panel, null, null)
}

internal fun ScreenDrawOverlayService.attachPopupPanelNearView(panel: LinearLayout, anchor: View?) {
    val target = anchor ?: controlPill
    if (target == null || !target.isAttachedToWindow) {
        attachPopupPanelAt(panel, null, null)
        return
    }
    dismissAllPopups()
    wakeSmartToolbar()
    val loc = IntArray(2)
    target.getLocationOnScreen(loc)
    val anchorLeft = loc[0]
    val anchorTop = loc[1]
    val anchorBottom = anchorTop + target.height
    val anchorCenterX = anchorLeft + target.width / 2

    val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(320)
    val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(320)
    val panelW = minOf(screenW - dp(20), dp(370))
    val openBelow = anchorTop < screenH / 2
    val approxPanelH = dp(280)

    val initialY = if (openBelow) {
        (anchorBottom + dp(8)).coerceIn(dp(16), (screenH - dp(180)).coerceAtLeast(dp(16)))
    } else {
        (anchorTop - approxPanelH - dp(8)).coerceIn(dp(16), (screenH - approxPanelH - dp(16)).coerceAtLeast(dp(16)))
    }
    val params = WindowManager.LayoutParams(
        panelW,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayWindowType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = (anchorCenterX - panelW / 2).coerceIn(dp(10), (screenW - panelW - dp(10)).coerceAtLeast(dp(10)))
        y = initialY
    }
    panel.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
        if (!openBelow && v.height > 0 && v.isAttachedToWindow) {
            val refinedY = (anchorTop - v.height - dp(8)).coerceIn(dp(12), (screenH - v.height - dp(12)).coerceAtLeast(dp(12)))
            if (abs(params.y - refinedY) > dp(4)) {
                params.y = refinedY
                runCatching { windowManager.updateViewLayout(v, params) }
            }
        }
    }
    activePopupView = panel
    runCatching { windowManager.addView(panel, params) }
        .onFailure {
            activePopupView = null
            showToast("Could not open overlay menu")
        }
}

internal fun ScreenDrawOverlayService.attachPopupPanelAt(panel: LinearLayout, anchorX: Float?, anchorY: Float?) {
    dismissAllPopups()
    wakeSmartToolbar()
    val screenW = resources.displayMetrics.widthPixels
    val screenH = resources.displayMetrics.heightPixels
    val panelW = minOf(screenW - dp(20), dp(370))
    val params = WindowManager.LayoutParams(
        panelW,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayWindowType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply {
        if (anchorX != null && anchorY != null) {
            gravity = Gravity.TOP or Gravity.START
            val approxH = dp(260)
            x = (anchorX.toInt() - panelW / 2).coerceIn(dp(10), (screenW - panelW - dp(10)).coerceAtLeast(dp(10)))
            y = (anchorY.toInt() - approxH / 2).coerceIn(dp(16), (screenH - approxH - dp(16)).coerceAtLeast(dp(16)))
        } else {
            gravity = Gravity.CENTER
        }
    }
    activePopupView = panel
    runCatching { windowManager.addView(panel, params) }
        .onFailure {
            activePopupView = null
            showToast("Could not open overlay menu")
        }
}

internal fun ScreenDrawOverlayService.dismissAllPopups(reschedule: Boolean = true) {
    activePopupView?.let { runCatching { windowManager.removeView(it) } }
    activePopupView = null
    textInputOverlay?.let { runCatching { windowManager.removeView(it) } }
    textInputOverlay = null
    if (reschedule && !isServiceDestroyed) {
        scheduleSmartAutoFade()
        scheduleAutoTuck()
    }
}
