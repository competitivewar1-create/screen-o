package com.example.overlay

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.HandwritingAutoCorrectEngine
import com.example.data.OverlayCaptureRepository
import com.example.data.ScreenInkSettingsStore
import com.example.model.AppThemeMode
import com.example.model.EraserMode
import com.example.model.LaserMode
import com.example.model.LinePattern
import com.example.model.OverlayPaperStyle
import com.example.model.PenStyle
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarItemId
import com.example.service.ScreenInkTileService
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
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

class ScreenDrawOverlayService : Service() {

    companion object {
        private const val CHANNEL_ID = "atelier_overlay_channel"
        internal const val NOTIFICATION_ID = 4091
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

    internal val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    internal lateinit var windowManager: WindowManager
    internal lateinit var settingsStore: ScreenInkSettingsStore
    private lateinit var handwritingEngine: HandwritingAutoCorrectEngine
    internal lateinit var captureRepo: OverlayCaptureRepository
    internal var isServiceDestroyed = false
    internal var isOverlayReady = false
    internal var isScreenCapturing = false
    internal var pendingCropRect: Rect? = null
    internal var cropOverlayView: RegionCropOverlayView? = null
    internal var isRecording = false
    internal var recordingHasAudio = false
    internal var recordingStartMs = 0L
    internal var recordingElapsedSec = 0L
    internal var recordingOutputFile: File? = null
    internal var mediaRecorder: MediaRecorder? = null
    internal var recordingVirtualDisplay: VirtualDisplay? = null
    internal var recordingProjection: MediaProjection? = null
    internal var recordingBannerView: LinearLayout? = null
    internal var recordingBannerText: TextView? = null
    internal var recordingTickJob: Job? = null

    internal var canvasView: OverlayDrawingCanvasView? = null
    internal var canvasParams: WindowManager.LayoutParams? = null
    internal var controlPill: LinearLayout? = null
    internal var expandedRow: LinearLayout? = null
    internal var minimizedPill: LinearLayout? = null
    internal var controlParams: WindowManager.LayoutParams? = null
    internal var toolScrollView: HorizontalScrollView? = null
    internal var toolRow: LinearLayout? = null
    internal var lassoActionBar: LinearLayout? = null
    internal var activePopupView: LinearLayout? = null
    internal var lastAnchorView: View? = null
    internal var textInputOverlay: LinearLayout? = null
    internal var timerOverlayView: LinearLayout? = null
    internal var timerDisplayView: TextView? = null

    internal val toolbarButtons = mutableMapOf<ToolbarItemId, TextView>()
    internal val penBoxButtons = mutableMapOf<PenBoxSlot, ImageView>()
    internal var eyeToggleBtn: ImageView? = null

    internal var isHandPassThrough = false
    internal var isInkVisible = true
    internal var isMinimized = false
    internal var isToolbarLocked = false
    internal var activeTool = OverlayTool.PEN
    internal var activePenStyle = PenStyle.NORMAL
    internal var activeLinePattern = LinePattern.SOLID
    internal var activeLaserMode = LaserMode.SINGLE_COLOR
    internal var activeEraserMode = EraserMode.STROKE
    internal var activePaperStyle = OverlayPaperStyle.TRANSPARENT
    internal var activeWidthDp = 6f
    internal var inkOpacity = 1f
    internal var highlighterOpacity = 0.38f
    internal var angleSnap15 = true
    internal var customScrollWidthPx = -1
    internal var autoCorrectPenEnabled = false
    internal var paletteRefreshCount = 0

    internal val readyPaletteSets = listOf(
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
    internal var inkPalette = readyPaletteSets[0].copyOf()
    internal var activeColor = inkPalette[0]

    private val pendingAutoCorrectStrokeIds = mutableSetOf<Long>()
    private var autoCorrectDebounceJob: Job? = null
    internal var smartFadeJob: Job? = null
    internal var autoTuckJob: Job? = null
    internal var screenshotRestoreJob: Job? = null
    internal var timerJob: Job? = null
    internal var timerRunning = false
    internal var isCountdownMode = true
    internal var timerMillis = 60_000L

    internal var spotlightRadiusDp = 110f
    internal var isEdgeTucked = false
    internal var tuckedEdgeIsLeft = true
    internal var preTuckSavedX = -1
    internal var edgeTuckHandle: LinearLayout? = null
    internal var edgeTuckChevron: TextView? = null
    internal var edgeTuckDot: View? = null

    internal val overlayPrefs: SharedPreferences by lazy { openMigratedOverlayPrefs() }

    private fun openMigratedOverlayPrefs(): SharedPreferences {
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
        if (!startForegroundWithNotification()) {
            stopSelf()
            return
        }
        if (!attachOverlayViews()) {
            stopSelf()
            return
        }
        isOverlayReady = true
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
        if (!isOverlayReady || isServiceDestroyed) {
            stopSelf()
            return START_NOT_STICKY
        }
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
        isServiceDestroyed = true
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
        dismissAllPopups(reschedule = false)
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

    internal fun buildOverlayNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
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

    internal fun refreshNotification() {
        runCatching {
            val mgr = getSystemService(NotificationManager::class.java)
            mgr?.notify(NOTIFICATION_ID, buildOverlayNotification())
        }
    }

    private fun startForegroundWithNotification(): Boolean {
        return runCatching {
            val notification = buildOverlayNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrDefault(false)
    }

    internal fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    internal fun isDarkUi(): Boolean {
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

    internal fun runAutoCorrectOnOverlayStrokes(strokeIds: Set<Long>?) {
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

    internal fun computeDockedPosition(edge: ToolbarDockEdge): Pair<Int, Int> {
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

    internal fun applyAlpha(argb: Int, factor: Float): Int {
        val a = (Color.alpha(argb) * factor.coerceIn(0.05f, 1f)).roundToInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(argb), Color.green(argb), Color.blue(argb))
    }

    internal fun formatTimer(ms: Long): String {
        val totalSec = ms / 1000L
        return "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
    }

    internal fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    internal fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
