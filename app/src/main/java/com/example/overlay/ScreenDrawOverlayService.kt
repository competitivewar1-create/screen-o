package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LocalBillingRepository
import com.example.data.ScreenInkSettingsStore
import com.example.model.AppThemeMode
import com.example.model.EraserMode
import com.example.model.LaserMode
import com.example.model.LinePattern
import com.example.model.MascotId
import com.example.model.OverlayPaperStyle
import com.example.model.PenStyle
import com.example.model.SavedPenPreset
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarItemId
import com.example.model.ToolbarSize
import com.example.util.ImageUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

class ScreenDrawOverlayService : Service() {

    companion object {
        private const val CHANNEL_ID = "pandraw_overlay_channel"
        private const val NOTIFICATION_ID = 4091
        private const val ACTION_STOP = "com.example.overlay.ACTION_STOP"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, ScreenDrawOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScreenDrawOverlayService::class.java))
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var windowManager: WindowManager
    private lateinit var settingsStore: ScreenInkSettingsStore
    private lateinit var billingRepo: LocalBillingRepository

    private var canvasView: OverlayDrawingCanvasView? = null
    private var canvasParams: WindowManager.LayoutParams? = null
    private var controlPill: LinearLayout? = null
    private var expandedRow: LinearLayout? = null
    private var minimizedPill: TextView? = null
    private var controlParams: WindowManager.LayoutParams? = null
    private var toolScrollView: HorizontalScrollView? = null
    private var toolRow: LinearLayout? = null
    private var lassoActionBar: LinearLayout? = null
    private var activePopupView: LinearLayout? = null
    private var textInputOverlay: LinearLayout? = null
    private var timerOverlayView: LinearLayout? = null
    private var timerDisplayView: TextView? = null

    private val toolbarButtons = mutableMapOf<ToolbarItemId, TextView>()
    private var eyeToggleBtn: TextView? = null

    private var isHandPassThrough = false
    private var isInkVisible = true
    private var isMinimized = false
    private var isToolbarLocked = false
    private var activeTool = OverlayTool.PEN
    private var activePenStyle = PenStyle.NORMAL
    private var activeLinePattern = LinePattern.SOLID
    private var activeLaserMode = LaserMode.SINGLE_COLOR
    private var activeEraserMode = EraserMode.STROKE
    private var activePaperStyle = OverlayPaperStyle.TRANSPARENT
    private var activeWidthDp = 6f
    private var highlighterOpacity = 0.38f
    private var angleSnap15 = true
    private var customScrollWidthPx = -1

    private val inkPalette = intArrayOf(
        0xFF0B6E7A.toInt(),
        0xFF0F2433.toInt(),
        0xFFFF5A36.toInt(),
        0xFF2563EB.toInt(),
        0xFF059669.toInt(),
        0xFFF59E0B.toInt(),
        0xFFEC4899.toInt(),
        0xFFFFFFFF.toInt(),
    )
    private var activeColor = inkPalette[0]

    private var screenshotRestoreJob: Job? = null
    private var timerJob: Job? = null
    private var timerRunning = false
    private var isCountdownMode = true
    private var timerMillis = 60_000L

    private val overlayPrefs by lazy { getSharedPreferences("pandraw_overlay_prefs", MODE_PRIVATE) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        settingsStore = ScreenInkSettingsStore(this)
        billingRepo = LocalBillingRepository(this)
        customScrollWidthPx = overlayPrefs.getInt("bar_custom_w", -1)
        startForegroundWithNotification()
        if (!attachOverlayViews()) {
            stopSelf()
            return
        }
        _isRunning.value = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        syncSettingsToCanvas()
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        screenshotRestoreJob?.cancel()
        timerJob?.cancel()
        serviceScope.cancel()
        dismissAllPopups()
        canvasView?.let { runCatching { windowManager.removeView(it) } }
        controlPill?.let { runCatching { windowManager.removeView(it) } }
        lassoActionBar?.let { runCatching { windowManager.removeView(it) } }
        timerOverlayView?.let { runCatching { windowManager.removeView(it) } }
        canvasView = null
        controlPill = null
    }

    private fun startForegroundWithNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, ScreenDrawOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Turn Off", stopIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun isDarkUi(): Boolean = settingsStore.settings.value.themeMode == AppThemeMode.DARK

    private fun syncSettingsToCanvas() {
        val s = settingsStore.settings.value
        val pro = billingRepo.state.value.isPremium
        canvasView?.setPremiumState(pro)
        canvasView?.setInputSettings(s.inputDrawMode, s.palmRejectionEnabled, s.penButtonEraserEnabled)
        refreshToolbarStates()
    }

    private fun attachOverlayViews(): Boolean {
        return try {
            val s = settingsStore.settings.value
            val pro = billingRepo.state.value.isPremium
            val drawingView = OverlayDrawingCanvasView(
                context = this,
                onRequestTextAt = { x, y -> showTextEntryPopup(x, y) },
                onSelectionChanged = { hasSel -> updateLassoBarVisibility(hasSel) },
                onProFeatureBlocked = { msg -> showToast(msg) }
            ).apply {
                setPremiumState(pro)
                setInputSettings(s.inputDrawMode, s.palmRejectionEnabled, s.penButtonEraserEnabled)
                setStrokeColor(activeColor)
                setStrokeWidthDp(activeWidthDp)
                setTool(activeTool)
            }
            val dParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            canvasView = drawingView
            canvasParams = dParams
            windowManager.addView(drawingView, dParams)

            val pill = buildFloatingControlContainer()
            val pos = computeDockedPosition(s.toolbarDockEdge)
            val pParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = pos.first
                y = pos.second
            }
            controlPill = pill
            controlParams = pParams
            windowManager.addView(pill, pParams)
            buildLassoFloatingBar()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun computeDockedPosition(edge: ToolbarDockEdge): Pair<Int, Int> {
        val w = resources.displayMetrics.widthPixels.coerceAtLeast(320)
        val h = resources.displayMetrics.heightPixels.coerceAtLeast(320)
        val savedX = overlayPrefs.getInt("pill_x", dp(12)).coerceIn(0, max(0, w - dp(90)))
        val savedY = overlayPrefs.getInt("pill_y", dp(84)).coerceIn(0, max(0, h - dp(80)))
        return when (edge) {
            ToolbarDockEdge.FLOAT -> savedX to savedY
            ToolbarDockEdge.LEFT -> dp(8) to savedY
            ToolbarDockEdge.RIGHT -> max(0, w - dp(280)) to savedY
            ToolbarDockEdge.TOP -> dp(12) to dp(48)
            ToolbarDockEdge.BOTTOM -> dp(12) to max(0, h - dp(120))
        }
    }

    private fun mascotEmoji(id: MascotId): String = when (id) {
        MascotId.TEAL_FOX -> "🦊"
        MascotId.CLOUD_OWL -> "🦉"
        MascotId.INK_FROG -> "🐸"
        MascotId.MINT_PANDA -> "🐼"
        MascotId.STAR_CAT -> "🐱"
        MascotId.ROBO_NIB -> "🤖"
        MascotId.ASTRO_DUCK -> "🦆"
        MascotId.DRAGON_BRUSH -> "🐉"
        MascotId.CYBER_KOI -> "🐟"
        MascotId.CORGI_ARTIST -> "🐶"
        MascotId.CRYSTAL_AXOLOTL -> "🦄"
        MascotId.GOLD_PHOENIX -> "🔥"
    }

    private fun buildFloatingControlContainer(): LinearLayout {
        val dark = isDarkUi()
        val s = settingsStore.settings.value
        val pillBg = if (dark) 0xF511212E.toInt() else 0xF8FFFFFF.toInt()
        val borderCol = if (dark) 0x8834D399.toInt() else 0x880B6E7A.toInt()
        val textCol = if (dark) Color.WHITE else 0xFF0F2433.toInt()

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val mini = TextView(this).apply {
            text = "${mascotEmoji(s.selectedMascot)} ScreenInk"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                setColor(0xFF0B6E7A.toInt())
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.WHITE)
            }
            elevation = dp(10).toFloat()
            visibility = View.GONE
            contentDescription = "Expand ScreenInk toolbar"
        }
        attachDragOrClickListener(mini) { toggleMinimized(false) }
        minimizedPill = mini
        wrapper.addView(mini)

        val expanded = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                setColor(pillBg)
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), borderCol)
            }
            elevation = dp(10).toFloat()
        }

        val grip = TextView(this).apply {
            text = "⋮⋮"
            setTextColor(0xFF648296.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(6), dp(8), dp(6), dp(8))
            contentDescription = "Drag floating toolbar"
        }
        attachDragOrClickListener(grip) {
            isToolbarLocked = !isToolbarLocked
            showToast(if (isToolbarLocked) "Toolbar position locked" else "Toolbar position unlocked")
        }
        expanded.addView(grip)

        val scrollWidth = resolveToolbarScrollWidthPx(s.toolbarSize)
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(scrollWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        toolScrollView = scroll
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        toolRow = row
        populateToolbarButtons(row)
        scroll.addView(row)
        expanded.addView(scroll)

        // Show/Hide ink + Collapse to mascot pill
        val eye = TextView(this).apply {
            text = "👁"
            setTextColor(textCol)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(8), dp(6), dp(6), dp(6))
            contentDescription = "Show or hide overlay ink"
            setOnClickListener {
                isInkVisible = !isInkVisible
                canvasView?.visibility = if (isInkVisible) View.VISIBLE else View.GONE
                alpha = if (isInkVisible) 1f else 0.45f
            }
        }
        eyeToggleBtn = eye
        expanded.addView(eye)

        val collapseBtn = TextView(this).apply {
            text = mascotEmoji(s.selectedMascot)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            contentDescription = "Collapse toolbar to mascot pill"
            setOnClickListener { toggleMinimized(true) }
        }
        expanded.addView(collapseBtn)

        val resizeHandle = TextView(this).apply {
            text = "⇄"
            setTextColor(0xFF648296.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(4), dp(8), dp(6), dp(8))
            contentDescription = "Resize toolbar width"
        }
        attachHorizontalResizeListener(resizeHandle)
        expanded.addView(resizeHandle)

        expandedRow = expanded
        wrapper.addView(expanded)
        refreshToolbarStates()
        return wrapper
    }

    private fun populateToolbarButtons(row: LinearLayout) {
        row.removeAllViews()
        toolbarButtons.clear()
        val order = settingsStore.settings.value.toolbarOrder
        order.forEach { itemId ->
            val btn = TextView(this).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(10), dp(7), dp(10), dp(7))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(5) }
                setOnClickListener { onToolbarItemClicked(itemId) }
            }
            toolbarButtons[itemId] = btn
            row.addView(btn)
        }
    }

    private fun onToolbarItemClicked(itemId: ToolbarItemId) {
        when (itemId) {
            ToolbarItemId.HAND -> {
                toggleHandPassThrough(!isHandPassThrough)
            }
            ToolbarItemId.PEN -> {
                if (isHandPassThrough) toggleHandPassThrough(false)
                if (activeTool == OverlayTool.PEN && activePopupView == null) {
                    showPenPopup()
                } else {
                    dismissAllPopups()
                    activeTool = OverlayTool.PEN
                    canvasView?.setTool(OverlayTool.PEN)
                }
            }
            ToolbarItemId.HIGHLIGHTER -> {
                if (isHandPassThrough) toggleHandPassThrough(false)
                if (activeTool == OverlayTool.HIGHLIGHTER && activePopupView == null) {
                    showHighlighterPopup()
                } else {
                    dismissAllPopups()
                    activeTool = OverlayTool.HIGHLIGHTER
                    canvasView?.setTool(OverlayTool.HIGHLIGHTER)
                }
            }
            ToolbarItemId.PAPER -> {
                if (activePopupView != null) dismissAllPopups() else showPaperPopup()
            }
            ToolbarItemId.ERASER -> {
                if (isHandPassThrough) toggleHandPassThrough(false)
                if (activeTool == OverlayTool.ERASER && activePopupView == null) {
                    showEraserPopup()
                } else {
                    dismissAllPopups()
                    activeTool = OverlayTool.ERASER
                    canvasView?.setTool(OverlayTool.ERASER)
                }
            }
            ToolbarItemId.UNDO -> {
                canvasView?.undoLastStroke()
            }
            ToolbarItemId.MORE -> {
                if (activePopupView != null) dismissAllPopups() else showMorePopup()
            }
        }
        refreshToolbarStates()
    }

    private fun refreshToolbarStates() {
        val dark = isDarkUi()
        val inactiveBg = if (dark) 0xFF1A2F40.toInt() else 0xFFEBF4FB.toInt()
        val inactiveText = if (dark) Color.WHITE else 0xFF0F2433.toInt()
        val activeBg = 0xFF0B6E7A.toInt()
        val handBg = 0xFFFF5A36.toInt()

        toolbarButtons.forEach { (id, btn) ->
            val (label, selected, useHandAccent) = when (id) {
                ToolbarItemId.HAND -> Triple(if (isHandPassThrough) "✋ App" else "✋", isHandPassThrough, isHandPassThrough)
                ToolbarItemId.PEN -> Triple("✎ Pen", !isHandPassThrough && activeTool == OverlayTool.PEN, false)
                ToolbarItemId.HIGHLIGHTER -> Triple("🖍 Hi", !isHandPassThrough && activeTool == OverlayTool.HIGHLIGHTER, false)
                ToolbarItemId.PAPER -> Triple("📄 Paper", activePaperStyle != OverlayPaperStyle.TRANSPARENT, false)
                ToolbarItemId.ERASER -> Triple("⌫ Erase", !isHandPassThrough && activeTool == OverlayTool.ERASER, false)
                ToolbarItemId.UNDO -> Triple("↩", false, false)
                ToolbarItemId.MORE -> Triple("•••", activeTool !in setOf(OverlayTool.PEN, OverlayTool.HIGHLIGHTER, OverlayTool.ERASER), false)
            }
            btn.text = label
            btn.setTextColor(if (selected) Color.WHITE else inactiveText)
            btn.background = GradientDrawable().apply {
                setColor(when {
                    useHandAccent -> handBg
                    selected -> activeBg
                    else -> inactiveBg
                })
                cornerRadius = dp(16).toFloat()
            }
        }
    }

    private fun toggleHandPassThrough(passThrough: Boolean) {
        isHandPassThrough = passThrough
        val view = canvasView ?: return
        val params = canvasParams ?: return
        params.flags = if (!isHandPassThrough) {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        runCatching { windowManager.updateViewLayout(view, params) }
        refreshToolbarStates()
    }

    private fun toggleMinimized(minimize: Boolean) {
        isMinimized = minimize
        if (minimize) dismissAllPopups()
        expandedRow?.visibility = if (minimize) View.GONE else View.VISIBLE
        minimizedPill?.visibility = if (minimize) View.VISIBLE else View.GONE
    }

    private fun showPenPopup() {
        val builder = OverlayPopupPanelBuilder(this, isDarkUi())
        val isPro = billingRepo.state.value.isPremium
        val panel = builder.buildPenPopup(
            isPremium = isPro,
            activeStyle = activePenStyle,
            activePattern = activeLinePattern,
            activeWidthDp = activeWidthDp,
            activeColor = activeColor,
            palette = inkPalette,
            myPens = settingsStore.settings.value.myPens,
            onSelectStyle = { style ->
                if (style.isPremium && !isPro) {
                    showToast("${style.name.lowercase()} nib requires ScreenInk Pro")
                } else {
                    activePenStyle = style
                    canvasView?.setPenStyle(style)
                    showPenPopup()
                }
            },
            onSelectPattern = { pat ->
                activeLinePattern = pat
                canvasView?.setLinePattern(pat)
                showPenPopup()
            },
            onSelectWidth = { w ->
                activeWidthDp = w
                canvasView?.setStrokeWidthDp(w)
                showPenPopup()
            },
            onSelectColor = { c ->
                activeColor = c
                canvasView?.setStrokeColor(c)
                showPenPopup()
            },
            onApplyPreset = { preset ->
                activeColor = preset.colorArgb
                activeWidthDp = preset.strokeWidth
                activeLinePattern = preset.linePattern
                val resolvedStyle = if (preset.penStyle.isPremium && !isPro) PenStyle.NORMAL else preset.penStyle
                activePenStyle = resolvedStyle
                canvasView?.setStrokeColor(activeColor)
                canvasView?.setStrokeWidthDp(activeWidthDp)
                canvasView?.setLinePattern(activeLinePattern)
                canvasView?.setPenStyle(resolvedStyle)
                showToast("Applied ${preset.name}")
                dismissAllPopups()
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
                showPenPopup()
            },
            onClose = { dismissAllPopups() }
        )
        attachPopupPanel(panel)
    }

    private fun showHighlighterPopup() {
        val builder = OverlayPopupPanelBuilder(this, isDarkUi())
        val panel = builder.buildHighlighterPopup(
            activeOpacity = highlighterOpacity,
            activeWidthDp = activeWidthDp,
            activeColor = activeColor,
            palette = inkPalette,
            onOpacity = { op -> highlighterOpacity = op; canvasView?.setHighlighterOpacity(op); showHighlighterPopup() },
            onWidth = { w -> activeWidthDp = w; canvasView?.setStrokeWidthDp(w); showHighlighterPopup() },
            onColor = { c -> activeColor = c; canvasView?.setStrokeColor(c); showHighlighterPopup() },
            onClose = { dismissAllPopups() }
        )
        attachPopupPanel(panel)
    }

    private fun showPaperPopup() {
        val builder = OverlayPopupPanelBuilder(this, isDarkUi())
        val isPro = billingRepo.state.value.isPremium
        val panel = builder.buildPaperPopup(
            isPremium = isPro,
            activePaper = activePaperStyle,
            rulerVisible = canvasView?.rulerVisible == true,
            onSelectPaper = { paper ->
                if (paper.isPremium && !isPro) {
                    showToast("${paper.name.lowercase()} paper requires ScreenInk Pro")
                } else {
                    activePaperStyle = paper
                    canvasView?.setPaperStyle(paper)
                    refreshToolbarStates()
                    showPaperPopup()
                }
            },
            onToggleRuler = {
                if (!isPro) {
                    showToast("Interactive Ruler requires ScreenInk Pro")
                } else {
                    canvasView?.toggleRuler()
                    showPaperPopup()
                }
            },
            onClose = { dismissAllPopups() }
        )
        attachPopupPanel(panel)
    }

    private fun showEraserPopup() {
        val builder = OverlayPopupPanelBuilder(this, isDarkUi())
        val panel = builder.buildEraserPopup(
            activeMode = activeEraserMode,
            onSelectMode = { mode ->
                activeEraserMode = if (mode == EraserMode.CLEAR_ALL) EraserMode.STROKE else mode
                canvasView?.setEraserMode(mode)
                dismissAllPopups()
            },
            onClose = { dismissAllPopups() }
        )
        attachPopupPanel(panel)
    }

    private fun showMorePopup() {
        val builder = OverlayPopupPanelBuilder(this, isDarkUi())
        val isPro = billingRepo.state.value.isPremium
        val s = settingsStore.settings.value
        val panel = builder.buildMorePopup(
            isPremium = isPro,
            activeTool = activeTool,
            laserMode = activeLaserMode,
            angleSnap15 = angleSnap15,
            toolbarSize = s.toolbarSize,
            dockEdge = s.toolbarDockEdge,
            onSelectTool = { t ->
                if (isHandPassThrough) toggleHandPassThrough(false)
                activeTool = t
                canvasView?.setTool(t)
                refreshToolbarStates()
                dismissAllPopups()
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
            onToggleSnap15 = {
                angleSnap15 = !angleSnap15
                canvasView?.setAngleSnap15(angleSnap15)
                showMorePopup()
            },
            onRedo = { canvasView?.redoLastStroke(); dismissAllPopups() },
            onScreenshotHide = { triggerScreenshotHideMode() },
            onOpenTimer = {
                if (!isPro) {
                    showToast("Overlay Stopwatch / Countdown requires ScreenInk Pro")
                } else {
                    dismissAllPopups()
                    toggleTimerOverlay()
                }
            },
            onSavePng = { saveOverlayPng(); dismissAllPopups() },
            onCycleBarSize = {
                val all = ToolbarSize.entries
                val next = all[(all.indexOf(s.toolbarSize) + 1) % all.size]
                settingsStore.setToolbarSize(next)
                customScrollWidthPx = -1
                applyToolbarWidth(resolveToolbarScrollWidthPx(next))
                showMorePopup()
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
                showMorePopup()
            },
            onStopOverlay = { stopSelf() },
            onClose = { dismissAllPopups() }
        )
        attachPopupPanel(panel)
    }

    private fun attachPopupPanel(panel: LinearLayout) {
        dismissAllPopups()
        val params = WindowManager.LayoutParams(
            minOf(resources.displayMetrics.widthPixels - dp(24), dp(360)),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        activePopupView = panel
        windowManager.addView(panel, params)
    }

    private fun dismissAllPopups() {
        activePopupView?.let { runCatching { windowManager.removeView(it) } }
        activePopupView = null
        textInputOverlay?.let { runCatching { windowManager.removeView(it) } }
        textInputOverlay = null
    }

    private fun buildLassoFloatingBar() {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(0xF5FFFFFF.toInt())
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), 0xFF0B6E7A.toInt())
            }
            elevation = dp(10).toFloat()
            visibility = View.GONE
        }
        fun actionBtn(label: String, bg: Int, onClick: () -> Unit): TextView = TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply {
                setColor(bg)
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { onClick() }
        }
        bar.addView(actionBtn("Duplicate", 0xFF0B6E7A.toInt()) { canvasView?.duplicateSelection() })
        bar.addView(actionBtn("Delete", 0xFFDC2626.toInt()) { canvasView?.deleteSelection() })
        bar.addView(actionBtn("Done", 0xFF476275.toInt()) { canvasView?.clearSelection() })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(32)
        }
        lassoActionBar = bar
        windowManager.addView(bar, params)
    }

    private fun updateLassoBarVisibility(hasSelection: Boolean) {
        lassoActionBar?.visibility = if (hasSelection) View.VISIBLE else View.GONE
    }

    private fun triggerScreenshotHideMode() {
        dismissAllPopups()
        controlPill?.visibility = View.GONE
        lassoActionBar?.visibility = View.GONE
        showToast("Screenshot mode: toolbar hidden for 3.5s")
        screenshotRestoreJob?.cancel()
        screenshotRestoreJob = serviceScope.launch {
            delay(3500L)
            controlPill?.visibility = View.VISIBLE
        }
    }

    private fun toggleTimerOverlay() {
        if (timerOverlayView != null) {
            timerJob?.cancel()
            timerRunning = false
            runCatching { windowManager.removeView(timerOverlayView) }
            timerOverlayView = null
            timerDisplayView = null
            return
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(0xF8FFFFFF.toInt())
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), 0xFF0B6E7A.toInt())
            }
            elevation = dp(10).toFloat()
        }
        val display = TextView(this).apply {
            text = formatTimer(timerMillis)
            setTextColor(0xFF0F2433.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.MONOSPACE
            setPadding(dp(6), dp(4), dp(10), dp(4))
        }
        timerDisplayView = display
        box.addView(display)

        fun miniChip(txt: String, onClick: () -> Unit): TextView = TextView(this).apply {
            text = txt
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(9), dp(6), dp(9), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(4) }
            background = GradientDrawable().apply {
                setColor(0xFF0B6E7A.toInt())
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { onClick() }
        }
        box.addView(miniChip("▶/⏸") {
            timerRunning = !timerRunning
            if (timerRunning) startOverlayTimerTick() else timerJob?.cancel()
        })
        box.addView(miniChip(if (isCountdownMode) "Down" else "Up") {
            isCountdownMode = !isCountdownMode
            timerRunning = false
            timerJob?.cancel()
            timerMillis = if (isCountdownMode) 60_000L else 0L
            display.text = formatTimer(timerMillis)
        })
        box.addView(miniChip("✕") { toggleTimerOverlay() })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(14)
            y = dp(48)
        }
        timerOverlayView = box
        windowManager.addView(box, params)
    }

    private fun startOverlayTimerTick() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (timerRunning) {
                delay(1000L)
                if (isCountdownMode) {
                    timerMillis = (timerMillis - 1000L).coerceAtLeast(0L)
                    timerDisplayView?.text = formatTimer(timerMillis)
                    if (timerMillis <= 0L) {
                        timerRunning = false
                        playAlarmBeep()
                        showToast("Overlay Countdown finished!")
                    }
                } else {
                    timerMillis += 1000L
                    timerDisplayView?.text = formatTimer(timerMillis)
                }
            }
        }
    }

    private fun playAlarmBeep() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
            tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 800)
        }
    }

    private fun formatTimer(ms: Long): String {
        val totalSec = ms / 1000L
        return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
    }

    private fun showTextEntryPopup(worldX: Float, worldY: Float) {
        dismissAllPopups()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(0xF8FFFFFF.toInt())
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), 0xFF0B6E7A.toInt())
            }
            elevation = dp(12).toFloat()
        }
        val input = EditText(this).apply {
            hint = "Enter overlay text..."
            setHintTextColor(0xFF648296.toInt())
            setTextColor(0xFF0F2433.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            imeOptions = EditorInfo.IME_ACTION_DONE
            isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(dp(190), LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val addBtn = TextView(this).apply {
            text = "Add"
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(0xFF0B6E7A.toInt())
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener {
                val txt = input.text?.toString()?.trim().orEmpty()
                if (txt.isNotEmpty()) canvasView?.addTextAnnotation(txt, worldX, worldY)
                dismissAllPopups()
            }
        }
        val cancelBtn = TextView(this).apply {
            text = "✕"
            setTextColor(0xFF648296.toInt())
            setPadding(dp(10), dp(8), dp(6), dp(8))
            setOnClickListener { dismissAllPopups() }
        }
        container.addView(input)
        container.addView(addBtn)
        container.addView(cancelBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }
        textInputOverlay = container
        windowManager.addView(container, params)
        input.requestFocus()
    }

    private fun saveOverlayPng() {
        val view = canvasView ?: return
        val w = view.width.coerceAtLeast(320)
        val h = view.height.coerceAtLeast(320)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        c.drawColor(0xFFEBF4FB.toInt())
        view.draw(c)
        serviceScope.launch {
            val saved = ImageUtils.saveBitmapToGallery(this@ScreenDrawOverlayService, bitmap)
            bitmap.recycle()
            showToast(if (saved) "Saved PNG to Pictures/ScreenInk" else "Could not save overlay PNG")
        }
    }

    private fun resolveToolbarScrollWidthPx(size: ToolbarSize): Int {
        val maxW = (resources.displayMetrics.widthPixels - dp(152)).coerceAtLeast(dp(130))
        val target = if (customScrollWidthPx > 0) customScrollWidthPx else when (size) {
            ToolbarSize.SMALL -> dp(190)
            ToolbarSize.MEDIUM -> dp(285)
            ToolbarSize.LARGE -> dp(395)
        }
        return target.coerceIn(dp(120), maxW)
    }

    private fun applyToolbarWidth(widthPx: Int) {
        val scroll = toolScrollView ?: return
        val lp = scroll.layoutParams as? LinearLayout.LayoutParams ?: return
        lp.width = widthPx
        scroll.layoutParams = lp
        val pill = controlPill
        val params = controlParams
        if (pill != null && params != null) runCatching { windowManager.updateViewLayout(pill, params) }
    }

    private fun attachDragOrClickListener(target: View, onClick: (() -> Unit)?) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false
        target.setOnTouchListener { _, event ->
            val params = controlParams ?: return@setOnTouchListener false
            val pill = controlPill ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (!isToolbarLocked && (abs(dx) > 6 || abs(dy) > 6)) {
                        moved = true
                        val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(320)
                        val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(320)
                        params.x = (initialX + dx).coerceIn(0, max(0, screenW - dp(72)))
                        params.y = (initialY + dy).coerceIn(0, max(0, screenH - dp(64)))
                        runCatching { windowManager.updateViewLayout(pill, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        onClick?.invoke()
                    } else {
                        // Snap to nearest horizontal screen edge if within 24dp
                        val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(320)
                        if (params.x < dp(24)) params.x = dp(6)
                        else if (params.x > screenW - pill.width - dp(24)) params.x = max(0, screenW - pill.width - dp(6))
                        runCatching { windowManager.updateViewLayout(pill, params) }
                        overlayPrefs.edit().putInt("pill_x", params.x).putInt("pill_y", params.y).apply()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun attachHorizontalResizeListener(handle: View) {
        var initialWidth = 0
        var initialTouchX = 0f
        handle.setOnTouchListener { _, event ->
            val scroll = toolScrollView ?: return@setOnTouchListener false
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

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
