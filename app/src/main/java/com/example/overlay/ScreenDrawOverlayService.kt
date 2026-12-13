package com.example.overlay

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioManager
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.provider.Settings
import android.service.quicksettings.TileService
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
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.HandwritingAutoCorrectEngine
import com.example.data.OverlayCaptureRepository
import com.example.data.ScreenInkSettingsStore
import com.example.model.AppThemeMode
import com.example.model.CaptureKind
import com.example.model.EraserMode
import com.example.model.FloatingButtonStyle
import com.example.model.LaserMode
import com.example.model.LinePattern
import com.example.model.OverlayPaperStyle
import com.example.model.PenStyle
import com.example.model.SavedPenPreset
import com.example.model.StylusQuickMenuAction
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarItemId
import com.example.model.ToolbarSize
import com.example.service.ScreenInkTileService
import com.example.util.ImageUtils
import android.view.ViewConfiguration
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
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

class ScreenDrawOverlayService : Service() {

    companion object {
        private const val CHANNEL_ID = "atelier_overlay_channel"
        private const val NOTIFICATION_ID = 4091
        private const val ACTION_STOP = "com.example.overlay.ACTION_STOP"
        private const val ACTION_TOGGLE_DRAW = "com.example.overlay.ACTION_TOGGLE_DRAW"
        private const val ACTION_SNAP_SCREEN = "com.example.overlay.ACTION_SNAP_SCREEN"
        private const val ACTION_TOGGLE_MINIMIZE = "com.example.overlay.ACTION_TOGGLE_MINIMIZE"
        private const val ACTION_TOGGLE_RECORD = "com.example.overlay.ACTION_TOGGLE_RECORD"
        private const val ACTION_MEDIA_PROJECTION_RESULT = "com.example.overlay.ACTION_MEDIA_PROJECTION_RESULT"
        private const val ACTION_MEDIA_PROJECTION_CANCELLED = "com.example.overlay.ACTION_MEDIA_PROJECTION_CANCELLED"
        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_RESULT_DATA = "extra_result_data"
        private const val EXTRA_PROJECTION_MODE = "extra_projection_mode"
        private const val EXTRA_AUDIO_GRANTED = "extra_audio_granted"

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

        fun deliverScreenCapturePermission(
            context: Context,
            resultCode: Int,
            data: Intent,
            mode: String = OverlayScreenCaptureActivity.MODE_CAPTURE,
            audioGranted: Boolean = false,
        ) {
            val intent = Intent(context, ScreenDrawOverlayService::class.java).apply {
                action = ACTION_MEDIA_PROJECTION_RESULT
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putExtra(EXTRA_PROJECTION_MODE, mode)
                putExtra(EXTRA_AUDIO_GRANTED, audioGranted)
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
    private lateinit var handwritingEngine: HandwritingAutoCorrectEngine
    private lateinit var captureRepo: OverlayCaptureRepository
    private var isScreenCapturing = false
    private var pendingCropRect: Rect? = null
    private var cropOverlayView: RegionCropOverlayView? = null
    private var isRecording = false
    private var recordingHasAudio = false
    private var recordingStartMs = 0L
    private var recordingElapsedSec = 0L
    private var recordingOutputFile: File? = null
    private var mediaRecorder: MediaRecorder? = null
    private var recordingVirtualDisplay: VirtualDisplay? = null
    private var recordingProjection: MediaProjection? = null
    private var recordingBannerView: LinearLayout? = null
    private var recordingBannerText: TextView? = null
    private var recordingTickJob: Job? = null

    private var canvasView: OverlayDrawingCanvasView? = null
    private var canvasParams: WindowManager.LayoutParams? = null
    private var controlPill: LinearLayout? = null
    private var expandedRow: LinearLayout? = null
    private var minimizedPill: LinearLayout? = null
    private var controlParams: WindowManager.LayoutParams? = null
    private var toolScrollView: HorizontalScrollView? = null
    private var toolRow: LinearLayout? = null
    private var lassoActionBar: LinearLayout? = null
    private var activePopupView: LinearLayout? = null
    private var lastAnchorView: View? = null
    private var textInputOverlay: LinearLayout? = null
    private var timerOverlayView: LinearLayout? = null
    private var timerDisplayView: TextView? = null

    private val toolbarButtons = mutableMapOf<ToolbarItemId, TextView>()
    private val penBoxButtons = mutableMapOf<PenBoxSlot, ImageView>()
    private var eyeToggleBtn: ImageView? = null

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
    private var inkOpacity = 1f
    private var highlighterOpacity = 0.38f
    private var angleSnap15 = true
    private var customScrollWidthPx = -1
    private var autoCorrectPenEnabled = false
    private var paletteRefreshCount = 0

    private val readyPaletteSets = listOf(
        intArrayOf(
            0xFF141619.toInt(), 0xFF1C4ED8.toInt(), 0xFFD94E34.toInt(), 0xFF158062.toInt(),
            0xFFD98A1A.toInt(), 0xFF6D5BD0.toInt(), 0xFF0E7490.toInt(), 0xFFFFFFFF.toInt()
        ),
        intArrayOf(
            0xFF6B98FF.toInt(), 0xFFF27D66.toInt(), 0xFF10B981.toInt(), 0xFFF59E0B.toInt(),
            0xFF8B5CF6.toInt(), 0xFFE11D48.toInt(), 0xFF1E293B.toInt(), 0xFFFDE047.toInt()
        ),
        intArrayOf(
            0xFF1E3A8A.toInt(), 0xFFB91C1C.toInt(), 0xFF0F766E.toInt(), 0xFFB45309.toInt(),
            0xFF4338CA.toInt(), 0xFF334155.toInt(), 0xFFEC4899.toInt(), 0xFFFFFDF9.toInt()
        )
    )
    private var inkPalette = readyPaletteSets[0].copyOf()
    private var activeColor = inkPalette[0]

    private val pendingAutoCorrectStrokeIds = mutableSetOf<Long>()
    private var autoCorrectDebounceJob: Job? = null
    private var smartFadeJob: Job? = null
    private var autoTuckJob: Job? = null
    private var screenshotRestoreJob: Job? = null
    private var timerJob: Job? = null
    private var timerRunning = false
    private var isCountdownMode = true
    private var timerMillis = 60_000L

    private var spotlightRadiusDp = 110f
    private var isEdgeTucked = false
    private var tuckedEdgeIsLeft = true
    private var preTuckSavedX = -1
    private var edgeTuckHandle: LinearLayout? = null
    private var edgeTuckChevron: TextView? = null
    private var edgeTuckDot: View? = null

    private val overlayPrefs by lazy { openMigratedOverlayPrefs() }

    private fun openMigratedOverlayPrefs(): android.content.SharedPreferences {
        val target = getSharedPreferences("atelier_overlay_prefs", MODE_PRIVATE)
        if (target.all.isEmpty()) {
            val legacy = getSharedPreferences("pandraw_overlay_prefs", MODE_PRIVATE)
            if (legacy.all.isNotEmpty()) {
                val editor = target.edit()
                legacy.all.forEach { (k, v) ->
                    when (v) {
                        is Boolean -> editor.putBoolean(k, v)
                        is Int -> editor.putInt(k, v)
                        is Long -> editor.putLong(k, v)
                        is Float -> editor.putFloat(k, v)
                        is String -> editor.putString(k, v)
                    }
                }
                editor.apply()
            }
        }
        return target
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        settingsStore = ScreenInkSettingsStore(this)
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
        requestTileSync()
        serviceScope.launch {
            var isFirst = true
            settingsStore.settings.collect {
                if (isFirst) {
                    isFirst = false
                    return@collect
                }
                if (controlPill != null) {
                    syncSettingsToCanvas()
                }
            }
        }
        scheduleSmartAutoFade()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_DRAW -> {
                toggleHandPassThrough(!isHandPassThrough)
                showToast(if (isHandPassThrough) "Use Screen Mode" else "Draw Mode Active")
                return START_STICKY
            }
            ACTION_SNAP_SCREEN -> {
                dismissAllPopups()
                requestScreenCaptureToVault()
                return START_STICKY
            }
            ACTION_TOGGLE_MINIMIZE -> {
                toggleMinimized(!isMinimized)
                return START_STICKY
            }
            ACTION_TOGGLE_RECORD -> {
                toggleLessonRecording()
                return START_STICKY
            }
            ACTION_MEDIA_PROJECTION_CANCELLED -> {
                isScreenCapturing = false
                pendingCropRect = null
                showToast("Screen capture cancelled")
                return START_STICKY
            }
            ACTION_MEDIA_PROJECTION_RESULT -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val projectionMode = intent.getStringExtra(EXTRA_PROJECTION_MODE)
                    ?: OverlayScreenCaptureActivity.MODE_CAPTURE
                val audioGranted = intent.getBooleanExtra(EXTRA_AUDIO_GRANTED, false)
                val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode == Activity.RESULT_OK && resultData != null) {
                    if (projectionMode == OverlayScreenCaptureActivity.MODE_RECORD) {
                        startLessonRecordingWithProjection(resultCode, resultData, audioGranted)
                    } else {
                        val crop = pendingCropRect
                        pendingCropRect = null
                        captureScreenFrameWithProjection(resultCode, resultData, crop)
                    }
                } else {
                    isScreenCapturing = false
                    pendingCropRect = null
                    showToast("Screen permission not granted")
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
        requestTileSync()
        if (isRecording) {
            stopLessonRecording(silent = true)
        }
        dismissRegionCropOverlay()
        screenshotRestoreJob?.cancel()
        autoCorrectDebounceJob?.cancel()
        smartFadeJob?.cancel()
        autoTuckJob?.cancel()
        timerJob?.cancel()
        recordingTickJob?.cancel()
        serviceScope.cancel()
        dismissAllPopups()
        canvasView?.let { runCatching { windowManager.removeView(it) } }
        controlPill?.let { runCatching { windowManager.removeView(it) } }
        lassoActionBar?.let { runCatching { windowManager.removeView(it) } }
        timerOverlayView?.let { runCatching { windowManager.removeView(it) } }
        recordingBannerView?.let { runCatching { windowManager.removeView(it) } }
        canvasView = null
        controlPill = null
    }

    private fun requestTileSync() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                TileService.requestListeningState(
                    this,
                    ComponentName(this, ScreenInkTileService::class.java)
                )
            }
        }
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
        val drawIntent = PendingIntent.getService(
            this, 2,
            Intent(this, ScreenDrawOverlayService::class.java).setAction(ACTION_TOGGLE_DRAW),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snapIntent = PendingIntent.getService(
            this, 3,
            Intent(this, ScreenDrawOverlayService::class.java).setAction(ACTION_SNAP_SCREEN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val minIntent = PendingIntent.getService(
            this, 4,
            Intent(this, ScreenDrawOverlayService::class.java).setAction(ACTION_TOGGLE_MINIMIZE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val recIntent = PendingIntent.getService(
            this, 5,
            Intent(this, ScreenDrawOverlayService::class.java).setAction(ACTION_TOGGLE_RECORD),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, ScreenDrawOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val modeLabel = if (isHandPassThrough) "Use App (Tap: Draw)" else "Drawing (Tap: App)"
        val slideSuffix = canvasView?.let { " • Slide ${it.currentSlideIndex + 1}/${it.slideCount}" } ?: ""
        val title = if (isRecording) {
            "● REC ${formatTimer(recordingElapsedSec * 1000L)} • Atelier Lesson"
        } else {
            "${getString(R.string.overlay_notification_title)}$slideSuffix"
        }
        val contentText = if (isRecording) {
            if (recordingHasAudio) "Recording screen + mic • Tap Stop Rec to save to Vault"
            else "Recording screen • Tap Stop Rec to save to Vault"
        } else {
            "$modeLabel • Quick actions below"
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(openIntent)
            .addAction(
                android.R.drawable.ic_menu_edit,
                if (isHandPassThrough) "Draw" else "Use App",
                drawIntent
            )
            .addAction(android.R.drawable.ic_menu_camera, "Snap", snapIntent)

        if (isRecording) {
            builder.addAction(android.R.drawable.ic_media_pause, "Stop Rec", recIntent)
        } else {
            builder.addAction(
                android.R.drawable.ic_menu_view,
                if (isMinimized) "Full Bar" else "Float",
                minIntent
            )
        }
        return builder
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Off", stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun refreshNotification() {
        runCatching {
            val mgr = getSystemService(NotificationManager::class.java)
            mgr?.notify(NOTIFICATION_ID, buildOverlayNotification())
        }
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
        autoCorrectPenEnabled = s.autoCorrectHandwriting
        canvasView?.setPaperColor(s.overlayPaperColorArgb)
        canvasView?.setPaperOpacity(s.overlayPaperAlpha)
        canvasView?.setInputSettings(
            mode = s.inputDrawMode,
            palmRejection = s.palmRejectionEnabled,
            penBtnEraser = s.penButtonEraserEnabled,
            shortcutRing = s.penShortcutRingEnabled
        )
        canvasView?.setStrokeDynamics(
            stabilizerAmount = s.strokeStabilizerAmount,
            pressureIntensity = s.pressureCurveIntensity,
            smoothingEnabled = s.featureFlags.strokeSmoothingEnabled,
            pressureEnabled = s.featureFlags.pressureSensitivityEnabled
        )
        applyFloatingBarGlassAppearance()
        rebuildFloatingButtonContent()
        toolRow?.let { populateToolbarButtons(it) }
        refreshToolbarStates()
        scheduleSmartAutoFade()
        if (!s.autoTuckEdgeHandle && isEdgeTucked) {
            untuckFromEdge(reschedule = false)
        } else {
            scheduleAutoTuck()
        }
    }

    private fun attachOverlayViews(): Boolean {
        return try {
            val s = settingsStore.settings.value
            val drawingView = OverlayDrawingCanvasView(
                context = this,
                onRequestTextAt = { x, y -> showTextEntryPopup(x, y) },
                onSelectionChanged = { hasSel -> updateLassoBarVisibility(hasSel) },
                onPenStrokeCommitted = { strokeId -> handleOverlayPenStrokeCommitted(strokeId) },
                onRequestShortcutRing = { anchorX, anchorY ->
                    showShortcutRingPopup(anchorX, anchorY)
                }
            ).apply {
                setPaperColor(s.overlayPaperColorArgb)
                setPaperOpacity(s.overlayPaperAlpha)
                setInputSettings(s.inputDrawMode, s.palmRejectionEnabled, s.penButtonEraserEnabled, s.penShortcutRingEnabled)
                setStrokeDynamics(
                    stabilizerAmount = s.strokeStabilizerAmount,
                    pressureIntensity = s.pressureCurveIntensity,
                    smoothingEnabled = s.featureFlags.strokeSmoothingEnabled,
                    pressureEnabled = s.featureFlags.pressureSensitivityEnabled
                )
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


    private fun resolveGlassBackgroundColor(): Int {
        val s = settingsStore.settings.value
        val dark = isDarkUi()
        val alphaByte = (s.toolbarOpacity.coerceIn(0.32f, 0.98f) * 255f).roundToInt()
        return if (dark) Color.argb(alphaByte, 22, 26, 34) else Color.argb(alphaByte, 244, 241, 234)
    }

    private fun applyFloatingBarGlassAppearance() {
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

    private fun wakeSmartToolbar() {
        if (isEdgeTucked) {
            untuckFromEdge(reschedule = false)
        }
        controlPill?.animate()?.alpha(1f)?.setDuration(140)?.start()
        scheduleSmartAutoFade()
        scheduleAutoTuck()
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
            if (activePopupView == null && textInputOverlay == null && !isEdgeTucked) {
                controlPill?.animate()?.alpha(0.46f)?.setDuration(380)?.start()
            }
        }
    }

    private fun scheduleAutoTuck() {
        autoTuckJob?.cancel()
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

    private fun styleEdgeTuckHandle(leftEdge: Boolean) {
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

    private fun tuckToNearestEdge() {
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

    private fun untuckFromEdge(reschedule: Boolean = true) {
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

    private fun buildFloatingControlContainer(): LinearLayout {
        val dark = isDarkUi()
        val s = settingsStore.settings.value
        val textCol = if (dark) 0xFFF3F5F8.toInt() else 0xFF141619.toInt()
        val mutedCol = if (dark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt()

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val miniContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = dp(10).toFloat()
            visibility = View.GONE
        }
        minimizedPill = miniContainer
        rebuildFloatingButtonContent()
        wrapper.addView(miniContainer)

        val tuckDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply {
                bottomMargin = dp(4)
            }
        }
        edgeTuckDot = tuckDot
        val tuckChevron = TextView(this).apply {
            text = "›"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        edgeTuckChevron = tuckChevron
        val tuckHandle = LinearLayout(this).apply {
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

        val expanded = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(5), dp(8), dp(5))
            elevation = dp(12).toFloat()
        }

        val grip = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(32))
            setPadding(dp(4), dp(6), dp(4), dp(6))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(PenBoxIconFactory.createActionDrawable(this@ScreenDrawOverlayService, OverlayActionIcon.GRIP, mutedCol, 18))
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

        val eye = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginStart = dp(4); marginEnd = dp(4) }
            setPadding(dp(5), dp(5), dp(5), dp(5))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(
                PenBoxIconFactory.createActionDrawable(
                    this@ScreenDrawOverlayService,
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
                        this@ScreenDrawOverlayService,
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

        val floatPill = LinearLayout(this).apply {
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
            addView(ImageView(this@ScreenDrawOverlayService).apply {
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(4) }
                setImageDrawable(PenBoxIconFactory.createActionDrawable(this@ScreenDrawOverlayService, OverlayActionIcon.FLOAT_HUB, Color.WHITE, 15))
            })
            addView(TextView(this@ScreenDrawOverlayService).apply {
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

        val resizeHandle = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(30))
            setPadding(dp(4), dp(6), dp(4), dp(6))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(PenBoxIconFactory.createActionDrawable(this@ScreenDrawOverlayService, OverlayActionIcon.RESIZE, mutedCol, 18))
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

    private fun applyAlpha(argb: Int, factor: Float): Int {
        val a = (Color.alpha(argb) * factor.coerceIn(0.05f, 1f)).roundToInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(argb), Color.green(argb), Color.blue(argb))
    }

    private fun activeToolShortName(): String {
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

    private fun activeToolDrawable(sizeDp: Int = 22, darkSurface: Boolean = true): android.graphics.drawable.Drawable {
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

    private fun makeInkDotView(sizeDp: Int = 11): View = View(this).apply {
        val px = dp(sizeDp)
        layoutParams = LinearLayout.LayoutParams(px, px).apply { marginEnd = dp(6) }
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (isHandPassThrough) 0xFFD94E34.toInt() else activeColor)
            setStroke(dp(1), Color.WHITE)
        }
    }

    private fun rebuildFloatingButtonContent() {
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
                val hubZone = LinearLayout(this).apply {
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
                val modeZone = ImageView(this).apply {
                    val iconPx = dp((19 * scale).roundToInt().coerceIn(16, 24))
                    layoutParams = LinearLayout.LayoutParams(iconPx + dp(14), iconPx + dp(10))
                    setPadding(dp(7), dp(5), dp(7), dp(5))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageDrawable(
                        PenBoxIconFactory.createActionDrawable(
                            this@ScreenDrawOverlayService,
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
                val expandZone = ImageView(this).apply {
                    val iconPx = dp((18 * scale).roundToInt().coerceIn(15, 22))
                    layoutParams = LinearLayout.LayoutParams(iconPx + dp(12), iconPx + dp(10))
                    setPadding(dp(6), dp(5), dp(6), dp(5))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageDrawable(PenBoxIconFactory.createActionDrawable(this@ScreenDrawOverlayService, OverlayActionIcon.EXPAND, textCol, 18))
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
                val mainTap = LinearLayout(this).apply {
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
                val barChip = ImageView(this).apply {
                    val iconPx = dp((17 * scale).roundToInt().coerceIn(14, 21))
                    layoutParams = LinearLayout.LayoutParams(iconPx + dp(12), iconPx + dp(10))
                    setPadding(dp(6), dp(5), dp(6), dp(5))
                    setImageDrawable(PenBoxIconFactory.createActionDrawable(this@ScreenDrawOverlayService, OverlayActionIcon.EXPAND, Color.WHITE, 17))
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
                val core = LinearLayout(this).apply {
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
                val inner = LinearLayout(this).apply {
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
                val tab = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    addView(ImageView(context).apply {
                        val iconPx = dp((16 * scale).roundToInt().coerceIn(14, 20))
                        layoutParams = LinearLayout.LayoutParams(iconPx, iconPx).apply { bottomMargin = dp(4) }
                        setImageDrawable(PenBoxIconFactory.createActionDrawable(this@ScreenDrawOverlayService, OverlayActionIcon.GRIP, Color.WHITE, 16))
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
                    return ImageView(this).apply {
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
                        drawable = PenBoxIconFactory.createSlotDrawable(this, PenBoxSlot.PEN_NIB, activeColor, dark || (!isHandPassThrough && activeTool == OverlayTool.PEN), 20, activePenStyle),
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
                        drawable = PenBoxIconFactory.createSlotDrawable(this, PenBoxSlot.ERASER_NIB, activeColor, dark, 20),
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
                            this,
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
                        drawable = PenBoxIconFactory.createActionDrawable(this, OverlayActionIcon.CAPTURE, textCol, 18),
                        desc = "Capture Screen or Paper & PDF",
                        click = { anchor -> showCapturePopup(anchor) }
                    )
                )
                host.addView(
                    stripIconBtn(
                        drawable = PenBoxIconFactory.createActionDrawable(this, OverlayActionIcon.FLOAT_HUB, Color.WHITE, 18),
                        desc = "Open All-In-One Floating Hub",
                        highlighted = true,
                        click = { anchor -> showFloatingButtonQuickHub(anchor) },
                        longClick = { anchor -> showFloatingButtonCustomizerPopup(anchor) }
                    )
                )
                host.addView(
                    stripIconBtn(
                        drawable = PenBoxIconFactory.createActionDrawable(this, OverlayActionIcon.EXPAND, textCol, 18),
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

    private fun populateToolbarButtons(row: LinearLayout) {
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

    private fun buildAddToolChip(dark: Boolean): TextView = TextView(this).apply {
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

    private fun buildAllVisiblePenBoxRow(row: LinearLayout, dark: Boolean) {
        fun dividerView(): View = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(1), dp(26)).apply {
                marginStart = dp(4)
                marginEnd = dp(5)
            }
            setBackgroundColor(if (dark) 0x44FFFFFF else 0x3364748B)
        }

        val s = settingsStore.settings.value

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
            val iv = ImageView(this).apply {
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
        val paletteStar = TextView(this).apply {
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
            val btn = TextView(this).apply {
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

    private fun onPenBoxSlotClicked(slot: PenBoxSlot, anchorView: View) {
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

    private fun selectDrawingTool(tool: OverlayTool) {
        if (isHandPassThrough) toggleHandPassThrough(false)
        dismissAllPopups()
        activeTool = tool
        canvasView?.setTool(tool)
    }

    private fun onToolbarItemClicked(itemId: ToolbarItemId, anchorView: View? = null) {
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

    private fun refreshToolbarStates() {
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

    private fun toggleHandPassThrough(passThrough: Boolean) {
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

    private fun toggleMinimized(minimize: Boolean, silent: Boolean = false) {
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

    private fun currentPanelBuilder(): OverlayPopupPanelBuilder =
        OverlayPopupPanelBuilder(this, isDarkUi(), settingsStore.settings.value.toolbarOpacity)

    private fun pinCustomColorToBar(colorArgb: Int) {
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

    private fun showPenPopup(anchorView: View? = lastAnchorView) {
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

    private fun showAutoCorrectPopup(anchorView: View? = lastAnchorView) {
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

    private fun showFloatingButtonQuickHub(anchorView: View? = minimizedPill) {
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

    private fun showFloatingButtonCustomizerPopup(anchorView: View? = lastAnchorView) {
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

    private fun showShortcutRingPopup(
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

    private fun showHighlighterPopup(anchorView: View? = lastAnchorView) {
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

    private fun showShapePopup(anchorView: View? = lastAnchorView) {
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

    private fun showLaserPopup(anchorView: View? = lastAnchorView) {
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

    private fun showStickerPopup(anchorView: View? = lastAnchorView) {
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

    private fun showPaperPopup(anchorView: View? = lastAnchorView) {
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

    private fun showCapturePopup(anchorView: View? = lastAnchorView) {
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

    private fun showEraserPopup(anchorView: View? = lastAnchorView) {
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

    private fun showMorePopup(anchorView: View? = lastAnchorView) {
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

    private fun attachPopupPanel(panel: LinearLayout) {
        attachPopupPanelAt(panel, null, null)
    }

    private fun attachPopupPanelNearView(panel: LinearLayout, anchor: View?) {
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
        windowManager.addView(panel, params)
    }

    private fun attachPopupPanelAt(panel: LinearLayout, anchorX: Float?, anchorY: Float?) {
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
        windowManager.addView(panel, params)
    }

    private fun dismissAllPopups() {
        activePopupView?.let { runCatching { windowManager.removeView(it) } }
        activePopupView = null
        textInputOverlay?.let { runCatching { windowManager.removeView(it) } }
        textInputOverlay = null
        scheduleSmartAutoFade()
        scheduleAutoTuck()
    }

    private fun buildLassoFloatingBar() {
        val dark = isDarkUi()
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(resolveGlassBackgroundColor())
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), if (dark) 0xAA313949.toInt() else 0x99CBC3B4.toInt())
            }
            elevation = dp(12).toFloat()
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
                cornerRadius = dp(11).toFloat()
            }
            setOnClickListener { onClick() }
        }
        bar.addView(actionBtn("Auto-Text", 0xFF1C4ED8.toInt()) {
            val selIds = canvasView?.getSelectedItemIds().orEmpty()
            runAutoCorrectOnOverlayStrokes(selIds)
        })
        bar.addView(actionBtn("Duplicate", 0xFF158062.toInt()) { canvasView?.duplicateSelection() })
        bar.addView(actionBtn("Delete", 0xFFD94E34.toInt()) { canvasView?.deleteSelection() })
        bar.addView(actionBtn("Done", 0xFF313949.toInt()) { canvasView?.clearSelection() })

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
        val dark = isDarkUi()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(resolveGlassBackgroundColor())
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), if (dark) 0xAA313949.toInt() else 0x99CBC3B4.toInt())
            }
            elevation = dp(12).toFloat()
        }
        val display = TextView(this).apply {
            text = formatTimer(timerMillis)
            setTextColor(if (dark) 0xFFF3F5F8.toInt() else 0xFF141619.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(6), dp(4), dp(10), dp(4))
        }
        timerDisplayView = display
        box.addView(display)

        fun miniChip(txt: String, bg: Int = 0xFF1C4ED8.toInt(), onClick: () -> Unit): TextView = TextView(this).apply {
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
                setColor(bg)
                cornerRadius = dp(10).toFloat()
            }
            setOnClickListener { onClick() }
        }
        box.addView(miniChip("Start/Pause") {
            timerRunning = !timerRunning
            if (timerRunning) startOverlayTimerTick() else timerJob?.cancel()
        })
        box.addView(miniChip(if (isCountdownMode) "Down" else "Up", 0xFF313949.toInt()) {
            isCountdownMode = !isCountdownMode
            timerRunning = false
            timerJob?.cancel()
            timerMillis = if (isCountdownMode) 60_000L else 0L
            display.text = formatTimer(timerMillis)
        })
        box.addView(miniChip("Close", 0xFFD94E34.toInt()) { toggleTimerOverlay() })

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
        val dark = isDarkUi()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(if (dark) 0xF5161A22.toInt() else 0xF8FFFDF9.toInt())
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), if (dark) 0xFF313949.toInt() else 0xFFCBC3B4.toInt())
            }
            elevation = dp(12).toFloat()
        }
        val input = EditText(this).apply {
            hint = "Emoji / symbol..."
            setHintTextColor(if (dark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt())
            setTextColor(if (dark) 0xFFF3F5F8.toInt() else 0xFF141619.toInt())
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
                setColor(0xFF1C4ED8.toInt())
                cornerRadius = dp(11).toFloat()
            }
            setOnClickListener {
                val glyph = input.text?.toString()?.trim().orEmpty()
                val ok = settingsStore.addCustomSticker(glyph)
                showToast(if (ok) "Added $glyph" else "Could not add sticker")
                dismissAllPopups()
                showMorePopup()
            }
        }
        val cancelBtn = TextView(this).apply {
            text = "Close"
            setTextColor(if (dark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt())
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
        val dark = isDarkUi()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(if (dark) 0xF5161A22.toInt() else 0xF8FFFDF9.toInt())
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), if (dark) 0xFF313949.toInt() else 0xFFCBC3B4.toInt())
            }
            elevation = dp(12).toFloat()
        }
        val input = EditText(this).apply {
            hint = "Enter overlay text..."
            setHintTextColor(if (dark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt())
            setTextColor(if (dark) 0xFFF3F5F8.toInt() else 0xFF141619.toInt())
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
                setColor(0xFF1C4ED8.toInt())
                cornerRadius = dp(11).toFloat()
            }
            setOnClickListener {
                val txt = input.text?.toString()?.trim().orEmpty()
                if (txt.isNotEmpty()) canvasView?.addTextAnnotation(txt, worldX, worldY)
                dismissAllPopups()
            }
        }
        val cancelBtn = TextView(this).apply {
            text = "Close"
            setTextColor(if (dark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt())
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

    private fun exportAllOverlaySlidesToPdf() {
        val view = canvasView ?: return
        val bitmaps = view.renderAllSlidesBitmaps()
        if (bitmaps.isEmpty()) {
            showToast("Nothing to export")
            return
        }
        val paperColor = settingsStore.settings.value.overlayPaperColorArgb
        serviceScope.launch {
            val savedItems = mutableListOf<com.example.model.OverlayCaptureItem>()
            bitmaps.forEachIndexed { idx, bmp ->
                val item = captureRepo.saveCapture(
                    bitmap = bmp,
                    kind = CaptureKind.PAPER,
                    paperColorArgb = paperColor,
                    customTitle = "Slide ${idx + 1}/${bitmaps.size}"
                )
                bmp.recycle()
                if (item != null) savedItems.add(item)
            }
            val pdfResult = if (savedItems.isNotEmpty()) {
                captureRepo.exportCapturesAsPdf(
                    title = "Atelier Slides (${savedItems.size}p)",
                    items = savedItems,
                    saveToDownloads = true
                )
            } else null
            if (pdfResult != null) {
                showToast("Exported ${savedItems.size} slides to PDF (Downloads/Atelier & Vault)")
            } else {
                showToast("Saved ${savedItems.size} slides to Vault")
            }
        }
    }

    private fun dismissRegionCropOverlay() {
        cropOverlayView?.let { runCatching { windowManager.removeView(it) } }
        cropOverlayView = null
    }

    private fun startRegionCropCapture() {
        if (isScreenCapturing || cropOverlayView != null) {
            showToast("Crop or capture already active")
            return
        }
        controlPill?.visibility = View.GONE
        val cropView = RegionCropOverlayView(
            context = this,
            onConfirmCrop = { rect ->
                dismissRegionCropOverlay()
                controlPill?.visibility = View.VISIBLE
                pendingCropRect = rect
                requestScreenCaptureToVault(OverlayScreenCaptureActivity.MODE_CAPTURE)
            },
            onCancel = {
                dismissRegionCropOverlay()
                controlPill?.visibility = View.VISIBLE
                pendingCropRect = null
                showToast("Region crop cancelled")
            }
        )
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        cropOverlayView = cropView
        runCatching { windowManager.addView(cropView, params) }
            .onFailure {
                cropOverlayView = null
                controlPill?.visibility = View.VISIBLE
                showToast("Could not open region selector")
            }
    }

    private fun requestScreenCaptureToVault(
        mode: String = OverlayScreenCaptureActivity.MODE_CAPTURE,
    ) {
        if (mode == OverlayScreenCaptureActivity.MODE_CAPTURE && isScreenCapturing) {
            showToast("Capture already in progress...")
            return
        }
        if (mode == OverlayScreenCaptureActivity.MODE_CAPTURE) {
            isScreenCapturing = true
        }
        runCatching {
            val intent = Intent(this, OverlayScreenCaptureActivity::class.java).apply {
                putExtra(OverlayScreenCaptureActivity.EXTRA_PROJECTION_MODE, mode)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
            }
            startActivity(intent)
        }.onFailure {
            if (mode == OverlayScreenCaptureActivity.MODE_CAPTURE) {
                isScreenCapturing = false
                pendingCropRect = null
            }
            showToast("Could not open screen permission prompt")
        }
    }

    private fun toggleLessonRecording() {
        if (isRecording) {
            stopLessonRecording()
        } else {
            requestScreenCaptureToVault(OverlayScreenCaptureActivity.MODE_RECORD)
        }
    }

    private fun startLessonRecordingWithProjection(
        resultCode: Int,
        data: Intent,
        audioGranted: Boolean,
    ) {
        if (isRecording) return
        val hasMicPerm = audioGranted && ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        recordingHasAudio = hasMicPerm

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val fgTypes = if (hasMicPerm) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                }
                startForeground(NOTIFICATION_ID, buildOverlayNotification(), fgTypes)
            }

            val projMgr = getSystemService(MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
                ?: throw IllegalStateException("MediaProjectionManager unavailable")
            val projection = projMgr.getMediaProjection(resultCode, data)
                ?: throw IllegalStateException("Projection null")
            recordingProjection = projection

            val metrics = resources.displayMetrics
            val rawW = metrics.widthPixels.coerceAtLeast(360)
            val rawH = metrics.heightPixels.coerceAtLeast(640)
            val scale = minOf(1f, 1280f / max(rawW, rawH).toFloat())
            val recW = ((rawW * scale).toInt() / 2 * 2).coerceAtLeast(360)
            val recH = ((rawH * scale).toInt() / 2 * 2).coerceAtLeast(360)
            val densityDpi = metrics.densityDpi.coerceAtLeast(160)

            val outFile = captureRepo.createRecordingOutputFile()
            recordingOutputFile = outFile

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                if (hasMicPerm) {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                }
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                if (hasMicPerm) {
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioEncodingBitRate(96_000)
                    setAudioSamplingRate(44_100)
                }
                setVideoEncodingBitRate(3_500_000)
                setVideoFrameRate(30)
                setVideoSize(recW, recH)
                setOutputFile(outFile.absolutePath)
                prepare()
            }
            mediaRecorder = recorder

            val vd = projection.createVirtualDisplay(
                "AtelierLessonRec",
                recW,
                recH,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                null
            )
            recordingVirtualDisplay = vd
            recorder.start()

            isRecording = true
            recordingStartMs = System.currentTimeMillis()
            recordingElapsedSec = 0L
            showRecordingBanner()
            refreshNotification()

            recordingTickJob?.cancel()
            recordingTickJob = serviceScope.launch {
                while (isRecording) {
                    delay(1000L)
                    recordingElapsedSec = ((System.currentTimeMillis() - recordingStartMs) / 1000L).coerceAtLeast(0L)
                    recordingBannerText?.text = "● REC ${formatTimer(recordingElapsedSec * 1000L)}"
                    refreshNotification()
                }
            }
            showToast(if (hasMicPerm) "Lesson recording started (Screen + Mic)" else "Screen recording started")
        } catch (_: Exception) {
            stopLessonRecording(silent = true)
            showToast("Could not start lesson recording")
        }
    }

    private fun stopLessonRecording(silent: Boolean = false) {
        val elapsedMs = if (recordingStartMs > 0L) (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(1000L) else 1000L
        val outFile = recordingOutputFile
        val hadAudio = recordingHasAudio
        isRecording = false
        recordingTickJob?.cancel()
        recordingTickJob = null
        hideRecordingBanner()

        runCatching { mediaRecorder?.stop() }
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        runCatching { recordingVirtualDisplay?.release() }
        recordingVirtualDisplay = null
        runCatching { recordingProjection?.stop() }
        recordingProjection = null
        recordingOutputFile = null
        recordingStartMs = 0L
        recordingElapsedSec = 0L

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                startForeground(
                    NOTIFICATION_ID,
                    buildOverlayNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            }
        }
        refreshNotification()

        if (!silent && outFile != null && outFile.exists() && outFile.length() > 0L) {
            serviceScope.launch {
                val saved = captureRepo.registerRecording(
                    file = outFile,
                    durationMs = elapsedMs,
                    hasAudio = hadAudio
                )
                if (saved != null) {
                    showToast("Lesson video saved to Vault (${formatTimer(elapsedMs)})")
                }
            }
        } else {
            runCatching { outFile?.delete() }
        }
    }

    private fun showRecordingBanner() {
        hideRecordingBanner()
        val banner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                setColor(0xEE111827.toInt())
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), 0xFFEF4444.toInt())
            }
            elevation = dp(10).toFloat()
        }
        val label = TextView(this).apply {
            text = "● REC 00:00"
            setTextColor(0xFFFCA5A5.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            setPadding(0, 0, dp(10), 0)
        }
        recordingBannerText = label
        val stopChip = TextView(this).apply {
            text = "■ Stop"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                setColor(0xFFDC2626.toInt())
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { stopLessonRecording() }
        }
        banner.addView(label)
        banner.addView(stopChip)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(36)
        }
        recordingBannerView = banner
        runCatching { windowManager.addView(banner, params) }
    }

    private fun hideRecordingBanner() {
        recordingBannerView?.let { runCatching { windowManager.removeView(it) } }
        recordingBannerView = null
        recordingBannerText = null
    }

    private fun captureScreenFrameWithProjection(
        resultCode: Int,
        data: Intent,
        cropRect: Rect? = null,
    ) {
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
                    val finalBmp = if (cropRect != null) {
                        val l = cropRect.left.coerceIn(0, max(0, capturedBitmap.width - 16))
                        val t = cropRect.top.coerceIn(0, max(0, capturedBitmap.height - 16))
                        val w = cropRect.width().coerceIn(16, capturedBitmap.width - l)
                        val h = cropRect.height().coerceIn(16, capturedBitmap.height - t)
                        Bitmap.createBitmap(capturedBitmap, l, t, w, h).also {
                            if (it !== capturedBitmap) capturedBitmap.recycle()
                        }
                    } else {
                        capturedBitmap
                    }
                    val saved = captureRepo.saveCapture(
                        bitmap = finalBmp,
                        kind = CaptureKind.SCREEN,
                        paperColorArgb = if (activePaperStyle != OverlayPaperStyle.TRANSPARENT) {
                            settingsStore.settings.value.overlayPaperColorArgb
                        } else null,
                        customTitle = if (cropRect != null) "Region Crop" else null
                    )
                    finalBmp.recycle()
                    if (saved != null) {
                        val label = if (cropRect != null) "Cropped region saved" else "Screen captured"
                        showToast("$label to App Vault (${captureRepo.captures.value.size}) • Ready for PDF")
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !isRecording) {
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

        val thread = HandlerThread("AtelierCaptureThread").apply { start() }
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
                "AtelierCapture",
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
            showToast(if (saved) "Saved PNG to Pictures/Atelier" else "Could not save overlay PNG")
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

    private fun attachDragOrClickListener(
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
