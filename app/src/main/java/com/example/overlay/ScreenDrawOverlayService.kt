package com.example.overlay

import android.app.Activity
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
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioManager
import android.media.ImageReader
import android.media.ToneGenerator
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.HandwritingAutoCorrectEngine
import com.example.data.LocalBillingRepository
import com.example.data.OverlayCaptureRepository
import com.example.data.ScreenInkSettingsStore
import com.example.model.AppThemeMode
import com.example.model.CaptureKind
import com.example.model.EraserMode
import com.example.model.LaserMode
import com.example.model.LinePattern
import com.example.model.MascotId
import com.example.model.OverlayPaperStyle
import com.example.model.PenStyle
import com.example.model.SavedPenPreset
import com.example.model.StylusQuickMenuAction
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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

class ScreenDrawOverlayService : Service() {

    companion object {
        private const val CHANNEL_ID = "pandraw_overlay_channel"
        private const val NOTIFICATION_ID = 4091
        private const val ACTION_STOP = "com.example.overlay.ACTION_STOP"
        private const val ACTION_MEDIA_PROJECTION_RESULT = "com.example.overlay.ACTION_MEDIA_PROJECTION_RESULT"
        private const val ACTION_MEDIA_PROJECTION_CANCELLED = "com.example.overlay.ACTION_MEDIA_PROJECTION_CANCELLED"
        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_RESULT_DATA = "extra_result_data"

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

        fun deliverScreenCapturePermission(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenDrawOverlayService::class.java).apply {
                action = ACTION_MEDIA_PROJECTION_RESULT
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun notifyScreenCaptureCancelled(context: Context) {
            val intent = Intent(context, ScreenDrawOverlayService::class.java).apply {
                action = ACTION_MEDIA_PROJECTION_CANCELLED
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var windowManager: WindowManager
    private lateinit var settingsStore: ScreenInkSettingsStore
    private lateinit var billingRepo: LocalBillingRepository
    private lateinit var handwritingEngine: HandwritingAutoCorrectEngine
    private lateinit var captureRepo: OverlayCaptureRepository
    private var isScreenCapturing = false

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
    private val penBoxButtons = mutableMapOf<PenBoxSlot, ImageView>()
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
    private var autoCorrectPenEnabled = false
    private var paletteRefreshCount = 0

    private val readyPaletteSets = listOf(
        intArrayOf(
            0xFF0B6E7A.toInt(), 0xFF0F2433.toInt(), 0xFFFF5A36.toInt(), 0xFF2563EB.toInt(),
            0xFF059669.toInt(), 0xFFF59E0B.toInt(), 0xFFEC4899.toInt(), 0xFFFFFFFF.toInt()
        ),
        intArrayOf(
            0xFF6366F1.toInt(), 0xFF8B5CF6.toInt(), 0xFF06B6D4.toInt(), 0xFF10B981.toInt(),
            0xFFF97316.toInt(), 0xFFE11D48.toInt(), 0xFF1E293B.toInt(), 0xFFFDE047.toInt()
        ),
        intArrayOf(
            0xFF0F766E.toInt(), 0xFF0369A1.toInt(), 0xFF4338CA.toInt(), 0xFFB91C1C.toInt(),
            0xFFB45309.toInt(), 0xFF334155.toInt(), 0xFFEC4899.toInt(), 0xFFFAFAFA.toInt()
        )
    )
    private var inkPalette = readyPaletteSets[0].copyOf()
    private var activeColor = inkPalette[0]

    private val pendingAutoCorrectStrokeIds = mutableSetOf<Long>()
    private var autoCorrectDebounceJob: Job? = null
    private var smartFadeJob: Job? = null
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
        handwritingEngine = HandwritingAutoCorrectEngine(this)
        captureRepo = OverlayCaptureRepository.getInstance(this)
        autoCorrectPenEnabled = settingsStore.settings.value.autoCorrectHandwriting
        customScrollWidthPx = overlayPrefs.getInt("bar_custom_w", -1)
        startForegroundWithNotification()
        if (!attachOverlayViews()) {
            stopSelf()
            return
        }
        _isRunning.value = true
        scheduleSmartAutoFade()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_MEDIA_PROJECTION_CANCELLED -> {
                isScreenCapturing = false
                showToast("Screen capture cancelled")
                return START_STICKY
            }
            ACTION_MEDIA_PROJECTION_RESULT -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode == Activity.RESULT_OK && resultData != null) {
                    captureScreenFrameWithProjection(resultCode, resultData)
                } else {
                    isScreenCapturing = false
                    showToast("Screen capture permission not granted")
                }
                return START_STICKY
            }
        }
        syncSettingsToCanvas()
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        screenshotRestoreJob?.cancel()
        autoCorrectDebounceJob?.cancel()
        smartFadeJob?.cancel()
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

    private fun buildOverlayNotification(): Notification {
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
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Turn Off", stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun startForegroundWithNotification() {
        val notification = buildOverlayNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun isDarkUi(): Boolean {
        val s = settingsStore.settings.value
        return if (s.customTheme.enabled) s.customTheme.isDark else s.themeMode == AppThemeMode.DARK
    }

    private fun syncSettingsToCanvas() {
        val s = settingsStore.settings.value
        val pro = billingRepo.state.value.isPremium
        autoCorrectPenEnabled = s.autoCorrectHandwriting
        canvasView?.setPremiumState(pro)
        canvasView?.setPaperColor(s.overlayPaperColorArgb)
        canvasView?.setPaperOpacity(s.overlayPaperAlpha)
        canvasView?.setInputSettings(
            mode = s.inputDrawMode,
            palmRejection = s.palmRejectionEnabled,
            penBtnEraser = s.penButtonEraserEnabled,
            shortcutRing = s.penShortcutRingEnabled
        )
        applyFloatingBarGlassAppearance()
        toolRow?.let { populateToolbarButtons(it) }
        refreshToolbarStates()
        scheduleSmartAutoFade()
    }

    private fun attachOverlayViews(): Boolean {
        return try {
            val s = settingsStore.settings.value
            val pro = billingRepo.state.value.isPremium
            val drawingView = OverlayDrawingCanvasView(
                context = this,
                onRequestTextAt = { x, y -> showTextEntryPopup(x, y) },
                onSelectionChanged = { hasSel -> updateLassoBarVisibility(hasSel) },
                onProFeatureBlocked = { msg -> showToast(msg) },
                onPenStrokeCommitted = { strokeId -> handleOverlayPenStrokeCommitted(strokeId) },
                onRequestShortcutRing = { anchorX, anchorY ->
                    showShortcutRingPopup(anchorX, anchorY)
                }
            ).apply {
                setPremiumState(pro)
                setPaperColor(s.overlayPaperColorArgb)
                setPaperOpacity(s.overlayPaperAlpha)
                setInputSettings(s.inputDrawMode, s.palmRejectionEnabled, s.penButtonEraserEnabled, s.penShortcutRingEnabled)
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

    private fun handleOverlayPenStrokeCommitted(strokeId: Long) {
        wakeSmartToolbar()
        if (!autoCorrectPenEnabled) return
        pendingAutoCorrectStrokeIds.add(strokeId)
        autoCorrectDebounceJob?.cancel()
        autoCorrectDebounceJob = serviceScope.launch {
            delay(1150L)
            val batch = pendingAutoCorrectStrokeIds.toSet()
            pendingAutoCorrectStrokeIds.clear()
            if (batch.isNotEmpty()) {
                runAutoCorrectOnOverlayStrokes(batch)
            }
        }
    }

    private fun runAutoCorrectOnOverlayStrokes(strokeIds: Set<Long>?) {
        val view = canvasView ?: return
        val (ids, pointStrokes) = view.getStrokesForRecognition(strokeIds)
        if (ids.isEmpty() || pointStrokes.isEmpty()) {
            showToast("Write something with Pen first")
            return
        }
        val s = settingsStore.settings.value
        serviceScope.launch {
            val result = handwritingEngine.recognizePointStrokes(
                strokes = pointStrokes,
                languageTag = s.handwritingLanguageTag,
                fallbackAppLanguage = s.language
            )
            if (result == null || result.correctedText.isBlank()) {
                showToast("Could not recognize handwriting")
                return@launch
            }
            val bounds = view.getStrokesBounds(ids) ?: return@launch
            view.replaceStrokesWithText(
                strokeIds = ids,
                text = result.correctedText,
                x = bounds.first,
                y = bounds.second,
                textSizePx = bounds.third
            )
            showToast("✍ ${result.correctedText}")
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

    private fun resolveGlassBackgroundColor(): Int {
        val s = settingsStore.settings.value
        val dark = isDarkUi()
        val alphaByte = (s.toolbarOpacity.coerceIn(0.32f, 0.98f) * 255f).roundToInt()
        return if (dark) Color.argb(alphaByte, 16, 33, 46) else Color.argb(alphaByte, 250, 253, 255)
    }

    private fun applyFloatingBarGlassAppearance() {
        val dark = isDarkUi()
        val pillBg = resolveGlassBackgroundColor()
        val borderCol = if (dark) 0x7734D399 else 0x660B6E7A
        expandedRow?.background = GradientDrawable().apply {
            setColor(pillBg)
            cornerRadius = dp(26).toFloat()
            setStroke(dp(1), borderCol)
        }
        val s = settingsStore.settings.value
        val miniAlpha = ((s.toolbarOpacity.coerceIn(0.45f, 0.98f)) * 255f).roundToInt()
        minimizedPill?.background = GradientDrawable().apply {
            setColor(Color.argb(miniAlpha, 11, 110, 122))
            cornerRadius = dp(24).toFloat()
            setStroke(dp(1), 0xAAFFFFFF.toInt())
        }
    }

    private fun wakeSmartToolbar() {
        controlPill?.animate()?.alpha(1f)?.setDuration(140)?.start()
        scheduleSmartAutoFade()
    }

    private fun scheduleSmartAutoFade() {
        smartFadeJob?.cancel()
        val s = settingsStore.settings.value
        if (!s.smartAutoFadeToolbar) {
            controlPill?.alpha = 1f
            return
        }
        smartFadeJob = serviceScope.launch {
            delay(3600L)
            if (activePopupView == null && textInputOverlay == null) {
                controlPill?.animate()?.alpha(0.46f)?.setDuration(380)?.start()
            }
        }
    }

    private fun buildFloatingControlContainer(): LinearLayout {
        val dark = isDarkUi()
        val s = settingsStore.settings.value
        val textCol = if (dark) Color.WHITE else 0xFF0F2433.toInt()

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val mini = TextView(this).apply {
            text = "⛶ Exit Fullscreen"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(10), dp(14), dp(10))
            elevation = dp(10).toFloat()
            visibility = View.GONE
            contentDescription = "Exit fullscreen and expand ScreenInk toolbar"
        }
        attachDragOrClickListener(mini) { toggleMinimized(false) }
        minimizedPill = mini
        wrapper.addView(mini)

        val expanded = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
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
            wakeSmartToolbar()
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

        val eye = TextView(this).apply {
            text = "👁"
            setTextColor(textCol)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(8), dp(6), dp(6), dp(6))
            contentDescription = "Show or hide overlay ink"
            setOnClickListener {
                wakeSmartToolbar()
                isInkVisible = !isInkVisible
                canvasView?.visibility = if (isInkVisible) View.VISIBLE else View.GONE
                alpha = if (isInkVisible) 1f else 0.45f
            }
        }
        eyeToggleBtn = eye
        expanded.addView(eye)

        val fullscreenBtn = TextView(this).apply {
            text = "⛶"
            setTextColor(textCol)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), dp(6), dp(6), dp(6))
            contentDescription = "Fullscreen canvas & long-press menu"
            setOnClickListener { toggleMinimized(true) }
        }
        expanded.addView(fullscreenBtn)

        val collapseBtn = TextView(this).apply {
            text = mascotEmoji(s.selectedMascot)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(4), dp(6), dp(6), dp(6))
            contentDescription = "Collapse toolbar to fullscreen pill"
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
        applyFloatingBarGlassAppearance()
        wrapper.addView(expanded)
        refreshToolbarStates()
        return wrapper
    }

    private fun populateToolbarButtons(row: LinearLayout) {
        row.removeAllViews()
        toolbarButtons.clear()
        penBoxButtons.clear()
        val s = settingsStore.settings.value
        val pro = billingRepo.state.value.isPremium
        val dark = isDarkUi()

        if (s.penBoxLayoutEnabled && !(s.shrinkToolbarToTwoTools && pro)) {
            buildAllVisiblePenBoxRow(row, dark, pro)
            return
        }

        val itemsToShow = if (s.shrinkToolbarToTwoTools && pro) {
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
                setOnClickListener { onToolbarItemClicked(itemId) }
                setOnLongClickListener {
                    if (itemId == ToolbarItemId.PEN) {
                        showShortcutRingPopup()
                        true
                    } else false
                }
            }
            toolbarButtons[itemId] = btn
            row.addView(btn)
        }
    }

    private fun buildAllVisiblePenBoxRow(row: LinearLayout, dark: Boolean, isPro: Boolean) {
        fun dividerView(): View = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(1), dp(26)).apply {
                marginStart = dp(4)
                marginEnd = dp(5)
            }
            setBackgroundColor(if (dark) 0x44FFFFFF else 0x3364748B)
        }

        // Quick Hand pass-through + Undo / Redo right on the Pen Box
        listOf(ToolbarItemId.HAND, ToolbarItemId.UNDO, ToolbarItemId.REDO).forEach { id ->
            val btn = TextView(this).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(8), dp(6), dp(8), dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(3) }
                setOnClickListener { onToolbarItemClicked(id) }
            }
            toolbarButtons[id] = btn
            row.addView(btn)
        }
        row.addView(dividerView())

        // All-visible Pen Box Nibs: Star Favorites, [T], Pen, Highlighter, Pink Eraser, Lasso, Shape Pen, Laser Pen
        val slots = listOf(
            PenBoxSlot.FAVORITES to "Open Pen Box Favorites & My Pens",
            PenBoxSlot.TEXT_BOX to "Text annotation tool",
            PenBoxSlot.PEN_NIB to "Pen tool (tap again for nibs & line style)",
            PenBoxSlot.HIGHLIGHTER_NIB to "Highlighter tool (tap again for opacity)",
            PenBoxSlot.ERASER_NIB to "Eraser tool (tap again for Pixel/Stroke/Clear)",
            PenBoxSlot.LASSO_NIB to "Lasso selection tool",
            PenBoxSlot.SHAPE_PEN_NIB to "Shape pen (Line/Arrow/Rect/Circle)",
            PenBoxSlot.LASER_PEN_NIB to "Laser pointer trail tool",
        )
        slots.forEach { (slot, desc) ->
            val iv = ImageView(this).apply {
                contentDescription = desc
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(4), dp(4), dp(4), dp(4))
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(36)).apply {
                    marginEnd = dp(3)
                }
                setOnClickListener { onPenBoxSlotClicked(slot) }
                setOnLongClickListener {
                    if (slot == PenBoxSlot.PEN_NIB) {
                        showShortcutRingPopup()
                        true
                    } else if (slot == PenBoxSlot.SHAPE_PEN_NIB) {
                        showMorePopup()
                        true
                    } else false
                }
            }
            penBoxButtons[slot] = iv
            row.addView(iv)
        }

        row.addView(dividerView())

        // Direct 2x5 Color Swatch Grid + Palette Star
        val tenColors = (inkPalette.toList() + listOf(0xFF000000.toInt(), 0xFF9333EA.toInt())).take(10)
        val gridCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(4) }
        }
        for (r in 0..1) {
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { if (r == 0) bottomMargin = dp(3) }
            }
            for (c in 0..4) {
                val color = tenColors[r * 5 + c]
                val isSelected = color == activeColor
                val swatch = View(this).apply {
                    contentDescription = "Select ink color"
                    layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply {
                        if (c < 4) marginEnd = dp(3)
                    }
                    background = GradientDrawable().apply {
                        setColor(color)
                        cornerRadius = dp(4).toFloat()
                        setStroke(
                            dp(if (isSelected) 2 else 1),
                            if (isSelected) 0xFF0284C7.toInt() else (if (dark) 0x77FFFFFF else 0x55334155)
                        )
                    }
                    setOnClickListener {
                        wakeSmartToolbar()
                        if (isHandPassThrough) toggleHandPassThrough(false)
                        activeColor = color
                        canvasView?.setStrokeColor(color)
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
        val paletteStar = TextView(this).apply {
            text = "★"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(if (dark) 0xFFFDE047.toInt() else 0xFF0B6E7A.toInt())
            setPadding(dp(4), dp(6), dp(6), dp(6))
            contentDescription = "Open Pen Box palettes & nib styles"
            setOnClickListener {
                wakeSmartToolbar()
                if (activePopupView != null) dismissAllPopups() else showPenPopup()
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
                context = this,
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

        // Right studio extras: Auto-Text, Snap & PDF Capture, Paper, More
        listOf(ToolbarItemId.AUTO_CORRECT, ToolbarItemId.SCREENSHOT, ToolbarItemId.PAPER, ToolbarItemId.MORE).forEach { id ->
            val btn = TextView(this).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(9), dp(7), dp(9), dp(7))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(4) }
                setOnClickListener { onToolbarItemClicked(id) }
            }
            toolbarButtons[id] = btn
            row.addView(btn)
        }
    }

    private fun onPenBoxSlotClicked(slot: PenBoxSlot) {
        wakeSmartToolbar()
        when (slot) {
            PenBoxSlot.FAVORITES -> if (activePopupView != null) dismissAllPopups() else showPenPopup()
            PenBoxSlot.TEXT_BOX -> onToolbarItemClicked(ToolbarItemId.TEXT)
            PenBoxSlot.PEN_NIB -> onToolbarItemClicked(ToolbarItemId.PEN)
            PenBoxSlot.HIGHLIGHTER_NIB -> onToolbarItemClicked(ToolbarItemId.HIGHLIGHTER)
            PenBoxSlot.ERASER_NIB -> onToolbarItemClicked(ToolbarItemId.ERASER)
            PenBoxSlot.LASSO_NIB -> onToolbarItemClicked(ToolbarItemId.LASSO)
            PenBoxSlot.SHAPE_PEN_NIB -> {
                if (isHandPassThrough) toggleHandPassThrough(false)
                val shapeCycle = listOf(OverlayTool.LINE, OverlayTool.ARROW, OverlayTool.RECT, OverlayTool.CIRCLE)
                val idx = shapeCycle.indexOf(activeTool)
                val nextShape = if (idx == -1) OverlayTool.LINE else shapeCycle[(idx + 1) % shapeCycle.size]
                selectDrawingTool(nextShape)
                val label = when (nextShape) {
                    OverlayTool.LINE -> "Line"
                    OverlayTool.ARROW -> "Arrow"
                    OverlayTool.RECT -> "Rectangle"
                    else -> "Circle"
                }
                showToast("Shape: $label")
            }
            PenBoxSlot.LASER_PEN_NIB -> onToolbarItemClicked(ToolbarItemId.LASER)
        }
        refreshToolbarStates()
    }

    private fun selectDrawingTool(tool: OverlayTool) {
        if (isHandPassThrough) toggleHandPassThrough(false)
        dismissAllPopups()
        activeTool = tool
        canvasView?.setTool(tool)
    }

    private fun onToolbarItemClicked(itemId: ToolbarItemId) {
        wakeSmartToolbar()
        val pro = billingRepo.state.value.isPremium
        when (itemId) {
            ToolbarItemId.HAND -> toggleHandPassThrough(!isHandPassThrough)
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
                    canvasView?.setEraserMode(EraserMode.STROKE)
                    canvasView?.setTool(OverlayTool.ERASER)
                }
            }
            ToolbarItemId.UNDO -> canvasView?.undoLastStroke()
            ToolbarItemId.REDO -> canvasView?.redoLastStroke()
            ToolbarItemId.MORE -> if (activePopupView != null) dismissAllPopups() else showMorePopup()
            ToolbarItemId.FOUNTAIN -> {
                if (!pro) showToast("Fountain nib requires ScreenInk Pro")
                else {
                    activePenStyle = PenStyle.FOUNTAIN
                    canvasView?.setPenStyle(PenStyle.FOUNTAIN)
                    selectDrawingTool(OverlayTool.PEN)
                }
            }
            ToolbarItemId.CALLIGRAPHY -> {
                if (!pro) showToast("Calligraphy nib requires ScreenInk Pro")
                else {
                    activePenStyle = PenStyle.CALLIGRAPHY
                    canvasView?.setPenStyle(PenStyle.CALLIGRAPHY)
                    selectDrawingTool(OverlayTool.PEN)
                }
            }
            ToolbarItemId.PENCIL -> {
                if (!pro) showToast("Pencil nib requires ScreenInk Pro")
                else {
                    activePenStyle = PenStyle.PENCIL
                    canvasView?.setPenStyle(PenStyle.PENCIL)
                    selectDrawingTool(OverlayTool.PEN)
                }
            }
            ToolbarItemId.LASER -> {
                activeLaserMode = LaserMode.SINGLE_COLOR
                canvasView?.setLaserMode(LaserMode.SINGLE_COLOR)
                selectDrawingTool(OverlayTool.LASER)
            }
            ToolbarItemId.RAINBOW_LASER -> {
                activeLaserMode = LaserMode.RAINBOW
                canvasView?.setLaserMode(LaserMode.RAINBOW)
                selectDrawingTool(OverlayTool.LASER)
            }
            ToolbarItemId.LASSO -> selectDrawingTool(OverlayTool.LASSO)
            ToolbarItemId.LINE -> selectDrawingTool(OverlayTool.LINE)
            ToolbarItemId.ARROW, ToolbarItemId.DOUBLE_ARROW -> selectDrawingTool(OverlayTool.ARROW)
            ToolbarItemId.RECT -> selectDrawingTool(OverlayTool.RECT)
            ToolbarItemId.CIRCLE -> selectDrawingTool(OverlayTool.CIRCLE)
            ToolbarItemId.TEXT -> selectDrawingTool(OverlayTool.TEXT)
            ToolbarItemId.STICKERS -> selectDrawingTool(OverlayTool.STICKER)
            ToolbarItemId.PIXEL_ERASER -> {
                activeEraserMode = EraserMode.PIXEL
                canvasView?.setEraserMode(EraserMode.PIXEL)
                selectDrawingTool(OverlayTool.ERASER)
            }
            ToolbarItemId.CLEAR_ALL -> canvasView?.clearStrokes()
            ToolbarItemId.RULER -> {
                if (!pro) showToast("Interactive Ruler requires ScreenInk Pro")
                else canvasView?.toggleRuler()
            }
            ToolbarItemId.AUTO_CORRECT -> showAutoCorrectPopup()
            ToolbarItemId.PALETTE -> showPenPopup()
            ToolbarItemId.TIMER -> {
                if (!pro) showToast("Screen Stopwatch & Countdown requires ScreenInk Pro")
                else toggleTimerOverlay()
            }
            ToolbarItemId.HIDE_INK -> {
                isInkVisible = !isInkVisible
                canvasView?.visibility = if (isInkVisible) View.VISIBLE else View.GONE
            }
            ToolbarItemId.SCREENSHOT -> showCapturePopup()
        }
        refreshToolbarStates()
    }

    private fun refreshToolbarStates() {
        val dark = isDarkUi()
        val glassChipAlpha = if (dark) 0xBB else 0xCC
        val inactiveBg = if (dark) Color.argb(glassChipAlpha, 26, 47, 64) else Color.argb(glassChipAlpha, 232, 243, 251)
        val inactiveText = if (dark) Color.WHITE else 0xFF0F2433.toInt()
        val activeBg = 0xEE0B6E7A.toInt()
        val handBg = 0xEEFF5A36.toInt()

        toolbarButtons.forEach { (id, btn) ->
            val (label, selected, useHandAccent) = when (id) {
                ToolbarItemId.HAND -> Triple(if (isHandPassThrough) "✋ App" else "✋", isHandPassThrough, isHandPassThrough)
                ToolbarItemId.PEN -> Triple(if (autoCorrectPenEnabled) "✎✍ Pen" else "✎ Pen", !isHandPassThrough && activeTool == OverlayTool.PEN, false)
                ToolbarItemId.HIGHLIGHTER -> Triple("🖍 Hi", !isHandPassThrough && activeTool == OverlayTool.HIGHLIGHTER, false)
                ToolbarItemId.PAPER -> Triple("📄 Paper", activePaperStyle != OverlayPaperStyle.TRANSPARENT, false)
                ToolbarItemId.ERASER -> Triple("⌫ Erase", !isHandPassThrough && activeTool == OverlayTool.ERASER, false)
                ToolbarItemId.UNDO -> Triple("↩", false, false)
                ToolbarItemId.MORE -> Triple("•••", activeTool !in setOf(OverlayTool.PEN, OverlayTool.HIGHLIGHTER, OverlayTool.ERASER), false)
                ToolbarItemId.AUTO_CORRECT -> Triple("✍ AutoTxt", autoCorrectPenEnabled, false)
                ToolbarItemId.SCREENSHOT -> Triple("📸 Snap", false, false)
                ToolbarItemId.RULER -> Triple("📏 Ruler", canvasView?.rulerVisible == true, false)
                ToolbarItemId.FOUNTAIN -> Triple("✒ Fnt", !isHandPassThrough && activeTool == OverlayTool.PEN && activePenStyle == PenStyle.FOUNTAIN, false)
                ToolbarItemId.CALLIGRAPHY -> Triple("🖋 Cal", !isHandPassThrough && activeTool == OverlayTool.PEN && activePenStyle == PenStyle.CALLIGRAPHY, false)
                ToolbarItemId.PENCIL -> Triple("✏ Pcl", !isHandPassThrough && activeTool == OverlayTool.PEN && activePenStyle == PenStyle.PENCIL, false)
                ToolbarItemId.LASER -> Triple("🔴 Lsr", !isHandPassThrough && activeTool == OverlayTool.LASER && activeLaserMode == LaserMode.SINGLE_COLOR, false)
                ToolbarItemId.RAINBOW_LASER -> Triple("🌈 Lsr", !isHandPassThrough && activeTool == OverlayTool.LASER && activeLaserMode == LaserMode.RAINBOW, false)
                ToolbarItemId.LASSO -> Triple("➰", !isHandPassThrough && activeTool == OverlayTool.LASSO, false)
                ToolbarItemId.LINE -> Triple("╱", !isHandPassThrough && activeTool == OverlayTool.LINE, false)
                ToolbarItemId.ARROW, ToolbarItemId.DOUBLE_ARROW -> Triple("↗", !isHandPassThrough && activeTool == OverlayTool.ARROW, false)
                ToolbarItemId.RECT -> Triple("▭", !isHandPassThrough && activeTool == OverlayTool.RECT, false)
                ToolbarItemId.CIRCLE -> Triple("◯", !isHandPassThrough && activeTool == OverlayTool.CIRCLE, false)
                ToolbarItemId.TEXT -> Triple("T", !isHandPassThrough && activeTool == OverlayTool.TEXT, false)
                ToolbarItemId.STICKERS -> Triple("⭐", !isHandPassThrough && activeTool == OverlayTool.STICKER, false)
                ToolbarItemId.PIXEL_ERASER -> Triple("🩹", !isHandPassThrough && activeTool == OverlayTool.ERASER && activeEraserMode == EraserMode.PIXEL, false)
                ToolbarItemId.REDO -> Triple("↪", false, false)
                else -> Triple(id.iconGlyph, false, false)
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
                    sizeDp = 30
                )
            )
            iv.translationY = if (selected) -dp(3).toFloat() else 0f
            iv.background = GradientDrawable().apply {
                setColor(if (selected) (if (dark) 0x550B6E7A else 0x330284C7) else Color.TRANSPARENT)
                cornerRadius = dp(10).toFloat()
                if (selected) setStroke(dp(1), 0xFF0284C7.toInt())
            }
        }
    }

    private fun toggleHandPassThrough(passThrough: Boolean) {
        isHandPassThrough = passThrough
        if (passThrough && settingsStore.settings.value.clearOnSwitchToHand && billingRepo.state.value.isPremium) {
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
        refreshToolbarStates()
    }

    private fun toggleMinimized(minimize: Boolean) {
        wakeSmartToolbar()
        isMinimized = minimize
        if (minimize) dismissAllPopups()
        canvasView?.setFullscreenMode(minimize)
        expandedRow?.visibility = if (minimize) View.GONE else View.VISIBLE
        minimizedPill?.visibility = if (minimize) View.VISIBLE else View.GONE
        if (minimize) {
            showToast("Fullscreen • Long-press anywhere for Quick Menu")
        }
    }

    private fun currentPanelBuilder(): OverlayPopupPanelBuilder =
        OverlayPopupPanelBuilder(this, isDarkUi(), settingsStore.settings.value.toolbarOpacity)

    private fun showPenPopup() {
        val builder = currentPanelBuilder()
        val isPro = billingRepo.state.value.isPremium
        val s = settingsStore.settings.value
        val panel = builder.buildPenPopup(
            isPremium = isPro,
            activeStyle = activePenStyle,
            activePattern = activeLinePattern,
            activeWidthDp = activeWidthDp,
            activeColor = activeColor,
            palette = inkPalette,
            savedPalettes = s.savedPalettes,
            myPens = s.myPens,
            autoCorrectEnabled = autoCorrectPenEnabled,
            onToggleAutoCorrect = {
                autoCorrectPenEnabled = !autoCorrectPenEnabled
                settingsStore.setAutoCorrectHandwriting(autoCorrectPenEnabled)
                refreshToolbarStates()
                showToast(if (autoCorrectPenEnabled) "Auto-Correct Pen ON" else "Auto-Correct Pen OFF")
                showPenPopup()
            },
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
            onRefreshPalette = {
                if (!isPro && paletteRefreshCount >= 2) {
                    showToast("Free includes 2 refreshes; unlock unlimited in Pro")
                } else {
                    paletteRefreshCount++
                    inkPalette = readyPaletteSets[paletteRefreshCount % readyPaletteSets.size].copyOf()
                    activeColor = inkPalette.first()
                    canvasView?.setStrokeColor(activeColor)
                    showPenPopup()
                }
            },
            onSavePalette = {
                val ok = settingsStore.addColorPalette("Custom ${s.savedPalettes.size + 1}", inkPalette.take(5), isPro)
                showToast(if (ok) "Palette saved" else "Save up to 25 palettes in Pro")
                showPenPopup()
            },
            onApplySavedPalette = { pal ->
                val base = pal.colorsArgb + listOf(0xFF0F2433.toInt(), 0xFFFFFFFF.toInt(), 0xFFF59E0B.toInt())
                inkPalette = base.take(8).toIntArray()
                activeColor = inkPalette.first()
                canvasView?.setStrokeColor(activeColor)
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
                settingsStore.addPenPreset(preset, isPremium = isPro)
                showToast("Saved to My Pens")
                showPenPopup()
            },
            onClose = { dismissAllPopups() }
        )
        attachPopupPanel(panel)
    }

    private fun showAutoCorrectPopup() {
        val builder = currentPanelBuilder()
        val s = settingsStore.settings.value
        val panel = builder.buildAutoCorrectPopup(
            autoCorrectEnabled = autoCorrectPenEnabled,
            selectedLangTag = s.handwritingLanguageTag,
            onToggleAutoCorrect = {
                autoCorrectPenEnabled = !autoCorrectPenEnabled
                settingsStore.setAutoCorrectHandwriting(autoCorrectPenEnabled)
                refreshToolbarStates()
                showAutoCorrectPopup()
            },
            onSelectLanguageTag = { tag ->
                settingsStore.setHandwritingLanguageTag(tag)
                showAutoCorrectPopup()
            },
            onConvertRecentInkNow = {
                dismissAllPopups()
                runAutoCorrectOnOverlayStrokes(null)
            },
            onClose = { dismissAllPopups() }
        )
        attachPopupPanel(panel)
    }

    private fun showShortcutRingPopup(
        anchorX: Float? = null,
        anchorY: Float? = null,
        isCustomizing: Boolean = false,
    ) {
        val builder = currentPanelBuilder()
        val isPro = billingRepo.state.value.isPremium
        val currentSettings = settingsStore.settings.value
        val panel = builder.buildShortcutRingPopup(
            isPremium = isPro,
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
                refreshToolbarStates()
                dismissAllPopups()
            },
            onToggleCustomAction = { action ->
                val ok = settingsStore.toggleStylusQuickMenuAction(action)
                if (!ok) showToast("Keep 3 to 8 actions in Stylus Menu")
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
            onClose = { dismissAllPopups() }
        )
        attachPopupPanelAt(panel, anchorX, anchorY)
    }

    private fun showHighlighterPopup() {
        val builder = currentPanelBuilder()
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
        val builder = currentPanelBuilder()
        val isPro = billingRepo.state.value.isPremium
        val s = settingsStore.settings.value
        val panel = builder.buildPaperPopup(
            isPremium = isPro,
            activePaper = activePaperStyle,
            activePaperColorArgb = s.overlayPaperColorArgb,
            activePaperOpacity = s.overlayPaperAlpha,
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
            onSelectPaperColor = { colorArgb ->
                settingsStore.setOverlayPaperColorArgb(colorArgb)
                if (activePaperStyle == OverlayPaperStyle.TRANSPARENT) {
                    activePaperStyle = OverlayPaperStyle.BLANK
                    canvasView?.setPaperStyle(OverlayPaperStyle.BLANK)
                }
                canvasView?.setPaperColor(colorArgb)
                refreshToolbarStates()
                showPaperPopup()
            },
            onSelectPaperOpacity = { opacity ->
                settingsStore.setOverlayPaperAlpha(opacity)
                if (activePaperStyle == OverlayPaperStyle.TRANSPARENT) {
                    activePaperStyle = OverlayPaperStyle.BLANK
                    canvasView?.setPaperStyle(OverlayPaperStyle.BLANK)
                }
                canvasView?.setPaperOpacity(opacity)
                refreshToolbarStates()
                showPaperPopup()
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

    private fun showCapturePopup() {
        val builder = currentPanelBuilder()
        val panel = builder.buildCapturePopup(
            captureCount = captureRepo.captures.value.size,
            onCaptureScreen = {
                dismissAllPopups()
                requestScreenCaptureToVault()
            },
            onCapturePaper = {
                dismissAllPopups()
                capturePaperToVault()
            },
            onHideBarForScreenshot = { triggerScreenshotHideMode() },
            onOpenPaperColors = { showPaperPopup() },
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
        attachPopupPanel(panel)
    }

    private fun showEraserPopup() {
        val builder = currentPanelBuilder()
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
        val builder = currentPanelBuilder()
        val isPro = billingRepo.state.value.isPremium
        val s = settingsStore.settings.value
        val panel = builder.buildMorePopup(
            isPremium = isPro,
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
            customStickers = s.customStickers,
            onSelectTool = { t ->
                selectDrawingTool(t)
                refreshToolbarStates()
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
                showMorePopup()
            },
            onOpenAutoCorrect = { showAutoCorrectPopup() },
            onOpenShortcutRing = { showShortcutRingPopup() },
            onRedo = { canvasView?.redoLastStroke(); dismissAllPopups() },
            onOpenCaptureMenu = { showCapturePopup() },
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
            onCycleOpacity = {
                val levels = listOf(0.45f, 0.65f, 0.78f, 0.94f)
                val next = levels.firstOrNull { it > s.toolbarOpacity + 0.05f } ?: levels.first()
                settingsStore.setToolbarOpacity(next)
                applyFloatingBarGlassAppearance()
                showMorePopup()
            },
            onToggleSmartFade = {
                settingsStore.setSmartAutoFadeToolbar(!s.smartAutoFadeToolbar)
                scheduleSmartAutoFade()
                showMorePopup()
            },
            onToggleShrinkTwoTools = {
                if (!isPro) {
                    showToast("2-Tool Shrink requires ScreenInk Pro")
                } else {
                    settingsStore.setShrinkToolbarToTwoTools(!s.shrinkToolbarToTwoTools)
                    toolRow?.let { populateToolbarButtons(it) }
                    refreshToolbarStates()
                    showMorePopup()
                }
            },
            onToggleClearOnHand = {
                if (!isPro) {
                    showToast("Clear on Hand requires ScreenInk Pro")
                } else {
                    settingsStore.setClearOnSwitchToHand(!s.clearOnSwitchToHand)
                    showMorePopup()
                }
            },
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
        attachPopupPanelAt(panel, null, null)
    }

    private fun attachPopupPanelAt(panel: LinearLayout, anchorX: Float?, anchorY: Float?) {
        dismissAllPopups()
        wakeSmartToolbar()
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val panelW = minOf(screenW - dp(24), dp(370))
        val params = WindowManager.LayoutParams(
            panelW,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (anchorX != null && anchorY != null) {
                gravity = Gravity.TOP or Gravity.START
                val approxH = dp(240)
                x = (anchorX.toInt() - panelW / 2).coerceIn(dp(12), (screenW - panelW - dp(12)).coerceAtLeast(dp(12)))
                y = (anchorY.toInt() - approxH / 2).coerceIn(dp(24), (screenH - approxH - dp(24)).coerceAtLeast(dp(24)))
            } else {
                gravity = Gravity.CENTER
            }
        }
        activePopupView = panel
        windowManager.addView(panel, params)
    }

    private fun dismissAllPopups() {
        activePopupView?.let { runCatching { windowManager.removeView(it) } }
        activePopupView = null
        textInputOverlay?.let { runCatching { windowManager.removeView(it) } }
        textInputOverlay = null
        scheduleSmartAutoFade()
    }

    private fun buildLassoFloatingBar() {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(resolveGlassBackgroundColor())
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
        bar.addView(actionBtn("✍ Auto-Text", 0xFF0E7490.toInt()) {
            val selIds = canvasView?.getSelectedItemIds().orEmpty()
            runAutoCorrectOnOverlayStrokes(selIds)
        })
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
            wakeSmartToolbar()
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
                setColor(resolveGlassBackgroundColor())
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), 0xFF0B6E7A.toInt())
            }
            elevation = dp(10).toFloat()
        }
        val display = TextView(this).apply {
            text = formatTimer(timerMillis)
            setTextColor(if (isDarkUi()) Color.WHITE else 0xFF0F2433.toInt())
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

    private fun showAddStickerPopup() {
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
            hint = "Emoji / symbol..."
            setHintTextColor(0xFF648296.toInt())
            setTextColor(0xFF0F2433.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(dp(150), LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val addBtn = TextView(this).apply {
            text = "Save"
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(0xFF0B6E7A.toInt())
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener {
                val glyph = input.text?.toString()?.trim().orEmpty()
                val ok = settingsStore.addCustomSticker(glyph, billingRepo.state.value.isPremium)
                showToast(if (ok) "Added $glyph" else "Unlock up to 100 stickers in Pro")
                dismissAllPopups()
                showMorePopup()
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

    private fun capturePaperToVault() {
        val view = canvasView ?: return
        val paperColor = settingsStore.settings.value.overlayPaperColorArgb
        val bitmap = view.renderPaperBitmap()
        serviceScope.launch {
            val saved = captureRepo.saveCapture(
                bitmap = bitmap,
                kind = CaptureKind.PAPER,
                paperColorArgb = paperColor
            )
            bitmap.recycle()
            if (saved != null) {
                showToast("Paper saved to App Vault (${captureRepo.captures.value.size}) • Ready for PDF")
            } else {
                showToast("Could not save paper capture")
            }
        }
    }

    private fun requestScreenCaptureToVault() {
        if (isScreenCapturing) {
            showToast("Capture already in progress...")
            return
        }
        isScreenCapturing = true
        runCatching {
            val intent = Intent(this, OverlayScreenCaptureActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
            }
            startActivity(intent)
        }.onFailure {
            isScreenCapturing = false
            showToast("Could not open screen capture prompt")
        }
    }

    private fun captureScreenFrameWithProjection(resultCode: Int, data: Intent) {
        serviceScope.launch {
            var prevControlVis = View.VISIBLE
            var prevLassoVis = View.GONE
            var prevTimerVis = View.VISIBLE
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        NOTIFICATION_ID,
                        buildOverlayNotification(),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                    )
                }

                dismissAllPopups()
                prevControlVis = controlPill?.visibility ?: View.VISIBLE
                prevLassoVis = lassoActionBar?.visibility ?: View.GONE
                prevTimerVis = timerOverlayView?.visibility ?: View.VISIBLE

                controlPill?.visibility = View.INVISIBLE
                lassoActionBar?.visibility = View.INVISIBLE
                timerOverlayView?.visibility = View.INVISIBLE

                delay(380L)

                val metrics = resources.displayMetrics
                val width = metrics.widthPixels.coerceAtLeast(320)
                val height = metrics.heightPixels.coerceAtLeast(320)
                val densityDpi = metrics.densityDpi.coerceAtLeast(160)

                val capturedBitmap = withContext(Dispatchers.Default) {
                    acquireSingleScreenFrame(resultCode, data, width, height, densityDpi)
                }

                // Restore overlay UI right after frame acquisition
                controlPill?.visibility = prevControlVis
                lassoActionBar?.visibility = prevLassoVis
                timerOverlayView?.visibility = prevTimerVis
                wakeSmartToolbar()

                if (capturedBitmap != null) {
                    val saved = captureRepo.saveCapture(
                        bitmap = capturedBitmap,
                        kind = CaptureKind.SCREEN,
                        paperColorArgb = if (activePaperStyle != OverlayPaperStyle.TRANSPARENT) {
                            settingsStore.settings.value.overlayPaperColorArgb
                        } else null
                    )
                    capturedBitmap.recycle()
                    if (saved != null) {
                        showToast("Screen captured to App Vault (${captureRepo.captures.value.size}) • Ready for PDF")
                    } else {
                        showToast("Could not store screen capture")
                    }
                } else {
                    showToast("Screen capture timed out — try again")
                }
            } catch (_: SecurityException) {
                showToast("Screen capture permission denied by system")
            } catch (_: Exception) {
                showToast("Screen capture failed")
            } finally {
                controlPill?.visibility = prevControlVis
                lassoActionBar?.visibility = prevLassoVis
                timerOverlayView?.visibility = prevTimerVis
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    runCatching {
                        startForeground(
                            NOTIFICATION_ID,
                            buildOverlayNotification(),
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                        )
                    }
                }
                isScreenCapturing = false
            }
        }
    }

    private suspend fun acquireSingleScreenFrame(
        resultCode: Int,
        data: Intent,
        width: Int,
        height: Int,
        densityDpi: Int,
    ): Bitmap? {
        val projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager ?: return null
        val projection: MediaProjection = runCatching {
            projectionManager.getMediaProjection(resultCode, data)
        }.getOrNull() ?: return null

        val thread = HandlerThread("ScreenInkCaptureThread").apply { start() }
        val handler = Handler(thread.looper)
        var imageReader: ImageReader? = null
        var virtualDisplay: VirtualDisplay? = null
        val projectionCallback = object : MediaProjection.Callback() {
            override fun onStop() {
                runCatching { virtualDisplay?.release() }
                runCatching { imageReader?.close() }
            }
        }

        return try {
            projection.registerCallback(projectionCallback, handler)
            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader
            virtualDisplay = projection.createVirtualDisplay(
                "ScreenInkCapture",
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                handler
            )

            withTimeoutOrNull(2500L) {
                suspendCancellableCoroutine<Bitmap?> { cont ->
                    val captured = AtomicBoolean(false)
                    reader.setOnImageAvailableListener({ imgReader ->
                        if (captured.get()) return@setOnImageAvailableListener
                        val image = runCatching { imgReader.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                        try {
                            if (captured.compareAndSet(false, true)) {
                                val plane = image.planes.firstOrNull()
                                if (plane != null) {
                                    val buffer = plane.buffer
                                    val pixelStride = plane.pixelStride
                                    val rowStride = plane.rowStride
                                    val rowPadding = (rowStride - pixelStride * width).coerceAtLeast(0)
                                    val paddedWidth = width + rowPadding / pixelStride
                                    val rawBitmap = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
                                    rawBitmap.copyPixelsFromBuffer(buffer)
                                    val cropped = if (paddedWidth != width) {
                                        Bitmap.createBitmap(rawBitmap, 0, 0, width, height).also {
                                            rawBitmap.recycle()
                                        }
                                    } else {
                                        rawBitmap
                                    }
                                    if (cont.isActive) cont.resume(cropped)
                                } else {
                                    if (cont.isActive) cont.resume(null)
                                }
                            }
                        } catch (_: Exception) {
                            if (cont.isActive) cont.resume(null)
                        } finally {
                            runCatching { image.close() }
                        }
                    }, handler)
                    cont.invokeOnCancellation {
                        runCatching { reader.setOnImageAvailableListener(null, null) }
                    }
                }
            }
        } finally {
            runCatching { imageReader?.setOnImageAvailableListener(null, null) }
            runCatching { virtualDisplay?.release() }
            runCatching { imageReader?.close() }
            runCatching { projection.unregisterCallback(projectionCallback) }
            runCatching { projection.stop() }
            runCatching { thread.quitSafely() }
        }
    }

    private fun openCaptureVaultInApp() {
        runCatching {
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_ACTION, MainActivity.ACTION_OPEN_CAPTURE_VAULT)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(intent)
        }
    }

    private fun saveOverlayPng() {
        val view = canvasView ?: return
        val bitmap = view.renderPaperBitmap()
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
            wakeSmartToolbar()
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
