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
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.util.ImageUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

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

    private enum class OverlayTool {
        PEN,
        HIGHLIGHTER,
        LINE,
        RECT,
        CIRCLE,
        ARROW,
        TEXT,
        ERASER,
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var windowManager: WindowManager
    private var canvasView: OverlayDrawingCanvasView? = null
    private var canvasParams: WindowManager.LayoutParams? = null
    private var controlPill: LinearLayout? = null
    private var expandedRow: LinearLayout? = null
    private var minimizedPill: TextView? = null
    private var controlParams: WindowManager.LayoutParams? = null
    private var lockToggleButton: TextView? = null
    private var toolButton: TextView? = null
    private var sizeButton: TextView? = null
    private var barSizeButton: TextView? = null
    private var toolScrollView: HorizontalScrollView? = null
    private var colorDotView: View? = null
    private var visibilityButton: ImageButton? = null
    private var textInputOverlay: LinearLayout? = null

    private var isDrawLocked = false
    private var isInkVisible = true
    private var isMinimized = false
    private var activeTool = OverlayTool.PEN
    private val strokeSizesDp = floatArrayOf(3.5f, 7f, 13f)
    private var sizeIndex = 1
    private val toolbarWidthModesDp = intArrayOf(220, 340, 480)
    private var toolbarWidthModeIndex = 1
    private var customScrollWidthPx: Int = -1
    private val inkPalette = intArrayOf(
        0xFFFF5A36.toInt(), // Studio Vermilion
        0xFF38BDF8.toInt(), // Electric Cyan
        0xFF10B981.toInt(), // Emerald
        0xFFFBBF24.toInt(), // Amber Gold
        0xFFF3F6FA.toInt(), // Chalk White
        0xFF13161D.toInt(), // Ink Black
    )
    private var colorIndex = 0
    private val overlayPrefs by lazy {
        getSharedPreferences("pandraw_overlay_prefs", MODE_PRIVATE)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        toolbarWidthModeIndex = overlayPrefs.getInt("bar_size_idx", 1).coerceIn(0, toolbarWidthModesDp.lastIndex)
        customScrollWidthPx = overlayPrefs.getInt("bar_custom_w", -1)
        startForegroundWithNotification()
        val attached = attachOverlayViews()
        if (!attached) {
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
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        serviceScope.cancel()
        canvasView?.let { runCatching { windowManager.removeView(it) } }
        controlPill?.let { runCatching { windowManager.removeView(it) } }
        textInputOverlay?.let { runCatching { windowManager.removeView(it) } }
        canvasView = null
        controlPill = null
        textInputOverlay = null
    }

    private fun startForegroundWithNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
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
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun attachOverlayViews(): Boolean {
        return try {
            val drawingView = OverlayDrawingCanvasView(
                context = this,
                onRequestTextAt = { x, y -> showTextEntryPopup(x, y) }
            ).apply {
                setStrokeColor(inkPalette[colorIndex])
                setStrokeWidthDp(strokeSizesDp[sizeIndex])
                setTool(activeTool)
            }

            val dParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            canvasView = drawingView
            canvasParams = dParams
            windowManager.addView(drawingView, dParams)

            val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(320)
            val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(320)
            val savedX = overlayPrefs.getInt("pill_x", dp(12)).coerceIn(0, max(0, screenW - dp(80)))
            val savedY = overlayPrefs.getInt("pill_y", dp(84)).coerceIn(0, max(0, screenH - dp(80)))

            val pill = buildFloatingControlContainer()
            val pParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = savedX
                y = savedY
            }
            controlPill = pill
            controlParams = pParams
            windowManager.addView(pill, pParams)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun buildFloatingControlContainer(): LinearLayout {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Minimized Floating Pill (compact draggable bubble)
        val mini = TextView(this).apply {
            text = "✎ PanDraw"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                setColor(0xF2151A24.toInt())
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), 0xFFFF6E4E.toInt())
            }
            elevation = dp(10).toFloat()
            visibility = View.GONE
            contentDescription = "Expand floating toolbar"
        }
        attachDragOrClickListener(mini) { toggleMinimized(false) }
        minimizedPill = mini
        wrapper.addView(mini)

        // Expanded Floating Toolbar
        val expanded = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                setColor(0xF2151A24.toInt())
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), 0x6694A3B8)
            }
            elevation = dp(10).toFloat()
        }

        // Drag Grip
        val grip = TextView(this).apply {
            text = "⋮⋮"
            setTextColor(0xBB94A3B8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(6), dp(8), dp(8), dp(8))
            contentDescription = "Drag floating toolbar"
        }
        attachDragOrClickListener(grip, null)
        expanded.addView(grip)

        // Lock / Unlock Drawing Toggle (DRAW vs LOCKED PASS-THROUGH)
        val lockBtn = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(7), dp(10), dp(7))
            setOnClickListener { toggleDrawLock() }
        }
        lockToggleButton = lockBtn
        updateLockAppearance()
        expanded.addView(lockBtn)

        // Scrollable Tool Cluster (resizable width via preset chip or drag-resize grip)
        val initialScrollWidth = resolveToolbarScrollWidthPx()
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                initialScrollWidth,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(6)
            }
        }
        toolScrollView = scroll
        val toolRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Tool Cycle Chip (Pen -> Marker -> Line -> Rect -> Circle -> Arrow -> Text -> Eraser)
        val toolChip = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = GradientDrawable().apply {
                setColor(0xFF1E2634.toInt())
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), 0x44FFFFFF)
            }
            setOnClickListener {
                val all = OverlayTool.entries
                activeTool = all[(all.indexOf(activeTool) + 1) % all.size]
                canvasView?.setTool(activeTool)
                updateToolChip()
            }
        }
        toolButton = toolChip
        updateToolChip()
        toolRow.addView(toolChip)

        // Size Cycle Chip (S / M / L)
        val sizeChip = TextView(this).apply {
            setTextColor(0xFF38BDF8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(9), dp(7), dp(9), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(5) }
            background = GradientDrawable().apply {
                setColor(0xFF1E2634.toInt())
                cornerRadius = dp(16).toFloat()
            }
            setOnClickListener {
                sizeIndex = (sizeIndex + 1) % strokeSizesDp.size
                canvasView?.setStrokeWidthDp(strokeSizesDp[sizeIndex])
                updateSizeChip()
            }
        }
        sizeButton = sizeChip
        updateSizeChip()
        toolRow.addView(sizeChip)

        // Color Cycle Swatch
        val dot = View(this).apply {
            val size = dp(24)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginStart = dp(6)
                marginEnd = dp(4)
            }
            setOnClickListener {
                colorIndex = (colorIndex + 1) % inkPalette.size
                canvasView?.setStrokeColor(inkPalette[colorIndex])
                updateColorDot()
            }
            contentDescription = "Cycle ink color"
        }
        colorDotView = dot
        updateColorDot()
        toolRow.addView(dot)

        // Undo & Redo
        toolRow.addView(makeIconButton(android.R.drawable.ic_menu_revert, "Undo") {
            canvasView?.undoLastStroke()
        })
        toolRow.addView(makeIconButton(android.R.drawable.ic_menu_rotate, "Redo") {
            canvasView?.redoLastStroke()
        })

        // Show / Hide Drawing Overlay
        val visBtn = makeIconButton(android.R.drawable.ic_menu_view, "Show or hide overlay") {
            isInkVisible = !isInkVisible
            canvasView?.visibility = if (isInkVisible) View.VISIBLE else View.GONE
            visibilityButton?.setColorFilter(
                if (isInkVisible) Color.WHITE else 0xFF64748B.toInt()
            )
        }
        visibilityButton = visBtn
        toolRow.addView(visBtn)

        // Save Overlay PNG
        toolRow.addView(makeIconButton(android.R.drawable.ic_menu_save, "Save PNG") {
            saveOverlayPng()
        })

        // Clear
        toolRow.addView(makeIconButton(android.R.drawable.ic_menu_delete, "Clear overlay") {
            canvasView?.clearStrokes()
        })

        // Cycle Toolbar Size (Compact / Medium / Wide)
        val barSizeChip = TextView(this).apply {
            setTextColor(0xFF94A3B8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), dp(7), dp(8), dp(7))
            contentDescription = "Resize floating toolbar"
            setOnClickListener {
                customScrollWidthPx = -1
                toolbarWidthModeIndex = (toolbarWidthModeIndex + 1) % toolbarWidthModesDp.size
                applyToolbarWidth(resolveToolbarScrollWidthPx())
                overlayPrefs.edit()
                    .putInt("bar_size_idx", toolbarWidthModeIndex)
                    .putInt("bar_custom_w", -1)
                    .apply()
                updateBarSizeChip()
            }
        }
        barSizeButton = barSizeChip
        updateBarSizeChip()
        toolRow.addView(barSizeChip)

        // Minimize Toolbar
        val minBtn = TextView(this).apply {
            text = "—"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), dp(6), dp(8), dp(6))
            contentDescription = "Minimize toolbar"
            setOnClickListener { toggleMinimized(true) }
        }
        toolRow.addView(minBtn)

        // Close Overlay
        toolRow.addView(makeIconButton(android.R.drawable.ic_menu_close_clear_cancel, "Close overlay") {
            stopSelf()
        })

        scroll.addView(toolRow)
        expanded.addView(scroll)

        // Interactive Right-Edge Drag-Resize Handle
        val resizeHandle = TextView(this).apply {
            text = "⇄"
            setTextColor(0xBB94A3B8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(6), dp(8), dp(6), dp(8))
            contentDescription = "Drag horizontally to resize toolbar"
        }
        attachHorizontalResizeListener(resizeHandle)
        expanded.addView(resizeHandle)

        expandedRow = expanded
        wrapper.addView(expanded)
        return wrapper
    }

    private fun makeIconButton(iconRes: Int, description: String, onClick: () -> Unit): ImageButton {
        return ImageButton(this).apply {
            setImageResource(iconRes)
            setColorFilter(Color.WHITE)
            background = null
            contentDescription = description
            val size = dp(36)
            layoutParams = LinearLayout.LayoutParams(size, size)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setOnClickListener { onClick() }
        }
    }

    private fun toggleMinimized(minimize: Boolean) {
        isMinimized = minimize
        expandedRow?.visibility = if (minimize) View.GONE else View.VISIBLE
        minimizedPill?.visibility = if (minimize) View.VISIBLE else View.GONE
    }

    private fun toggleDrawLock() {
        isDrawLocked = !isDrawLocked
        updateLockAppearance()
        val view = canvasView ?: return
        val params = canvasParams ?: return
        params.flags = if (!isDrawLocked) {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        windowManager.updateViewLayout(view, params)
    }

    private fun updateLockAppearance() {
        val btn = lockToggleButton ?: return
        if (!isDrawLocked) {
            btn.text = "UNLOCKED"
            btn.background = GradientDrawable().apply {
                setColor(0xFFFF5A36.toInt())
                cornerRadius = dp(16).toFloat()
            }
        } else {
            btn.text = "LOCKED"
            btn.background = GradientDrawable().apply {
                setColor(0xFF334155.toInt())
                cornerRadius = dp(16).toFloat()
            }
        }
    }

    private fun updateToolChip() {
        val chip = toolButton ?: return
        chip.text = when (activeTool) {
            OverlayTool.PEN -> "Pen"
            OverlayTool.HIGHLIGHTER -> "Marker"
            OverlayTool.LINE -> "Line"
            OverlayTool.RECT -> "Rect"
            OverlayTool.CIRCLE -> "Circle"
            OverlayTool.ARROW -> "Arrow"
            OverlayTool.TEXT -> "Text"
            OverlayTool.ERASER -> "Eraser"
        }
    }

    private fun updateSizeChip() {
        val chip = sizeButton ?: return
        chip.text = when (sizeIndex) {
            0 -> "S"
            1 -> "M"
            else -> "L"
        }
    }

    private fun updateBarSizeChip() {
        val chip = barSizeButton ?: return
        chip.text = when {
            customScrollWidthPx > 0 -> "↔"
            toolbarWidthModeIndex == 0 -> "Bar:S"
            toolbarWidthModeIndex == 1 -> "Bar:M"
            else -> "Bar:L"
        }
    }

    private fun resolveToolbarScrollWidthPx(): Int {
        val maxScreenWidth = (resources.displayMetrics.widthPixels - dp(156)).coerceAtLeast(dp(120))
        val target = if (customScrollWidthPx > 0) {
            customScrollWidthPx
        } else {
            dp(toolbarWidthModesDp[toolbarWidthModeIndex])
        }
        return target.coerceIn(dp(120), maxScreenWidth)
    }

    private fun applyToolbarWidth(widthPx: Int) {
        val scroll = toolScrollView ?: return
        val lp = scroll.layoutParams as? LinearLayout.LayoutParams ?: return
        lp.width = widthPx
        scroll.layoutParams = lp
        val pill = controlPill
        val params = controlParams
        if (pill != null && params != null) {
            runCatching { windowManager.updateViewLayout(pill, params) }
        }
    }

    private fun updateColorDot() {
        val dot = colorDotView ?: return
        dot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(inkPalette[colorIndex])
            setStroke(dp(2), Color.WHITE)
        }
    }

    private fun showTextEntryPopup(worldX: Float, worldY: Float) {
        if (textInputOverlay != null) return
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(0xF8151A24.toInt())
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), 0xFFFF6E4E.toInt())
            }
            elevation = dp(12).toFloat()
        }
        val input = EditText(this).apply {
            hint = "Enter overlay text..."
            setHintTextColor(0xFF94A3B8.toInt())
            setTextColor(Color.WHITE)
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
                setColor(0xFFFF5A36.toInt())
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener {
                val txt = input.text?.toString()?.trim().orEmpty()
                if (txt.isNotEmpty()) {
                    canvasView?.addTextAnnotation(txt, worldX, worldY)
                }
                dismissTextPopup()
            }
        }
        val cancelBtn = TextView(this).apply {
            text = "✕"
            setTextColor(0xFF94A3B8.toInt())
            setPadding(dp(10), dp(8), dp(6), dp(8))
            setOnClickListener { dismissTextPopup() }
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
        ).apply {
            gravity = Gravity.CENTER
        }
        textInputOverlay = container
        windowManager.addView(container, params)
        input.requestFocus()
    }

    private fun dismissTextPopup() {
        textInputOverlay?.let { runCatching { windowManager.removeView(it) } }
        textInputOverlay = null
    }

    private fun saveOverlayPng() {
        val view = canvasView ?: return
        val w = view.width.coerceAtLeast(320)
        val h = view.height.coerceAtLeast(320)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        c.drawColor(0xFF0C0F16.toInt())
        view.draw(c)
        serviceScope.launch {
            val saved = ImageUtils.saveBitmapToGallery(this@ScreenDrawOverlayService, bitmap)
            bitmap.recycle()
            Toast.makeText(
                this@ScreenDrawOverlayService,
                if (saved) "Overlay PNG saved to Pictures/PanDraw" else "Could not save overlay PNG",
                Toast.LENGTH_SHORT
            ).show()
        }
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
                    if (abs(dx) > 6 || abs(dy) > 6) {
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
                        overlayPrefs.edit()
                            .putInt("pill_x", params.x)
                            .putInt("pill_y", params.y)
                            .apply()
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
                    initialWidth = scroll.width.takeIf { it > 0 } ?: resolveToolbarScrollWidthPx()
                    initialTouchX = event.rawX
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val maxW = (resources.displayMetrics.widthPixels - dp(156)).coerceAtLeast(dp(140))
                    val nextW = (initialWidth + dx).coerceIn(dp(120), maxW)
                    customScrollWidthPx = nextW
                    applyToolbarWidth(nextW)
                    updateBarSizeChip()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (customScrollWidthPx > 0) {
                        overlayPrefs.edit().putInt("bar_custom_w", customScrollWidthPx).apply()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private class OverlayDrawingCanvasView(
        context: Context,
        private val onRequestTextAt: (Float, Float) -> Unit,
    ) : View(context) {

        private sealed interface OverlayItem {
            data class StrokeItem(
                val path: Path,
                val points: List<Pair<Float, Float>>,
                val color: Int,
                val widthPx: Float,
                val alpha: Int,
            ) : OverlayItem

            data class ShapeItem(
                val tool: OverlayTool,
                val startX: Float,
                val startY: Float,
                val endX: Float,
                val endY: Float,
                val color: Int,
                val widthPx: Float,
            ) : OverlayItem

            data class TextItem(
                val text: String,
                val x: Float,
                val y: Float,
                val color: Int,
                val textSizePx: Float,
            ) : OverlayItem
        }

        private val items = mutableListOf<OverlayItem>()
        private val redoItems = mutableListOf<OverlayItem>()
        private var currentPoints = mutableListOf<Pair<Float, Float>>()
        private var currentPath: Path? = null
        private var shapeStartX = 0f
        private var shapeStartY = 0f
        private var shapeEndX = 0f
        private var shapeEndY = 0f
        private var isDrawingShape = false
        private var activeColor = 0xFFFF5A36.toInt()
        private var currentTool = OverlayTool.PEN
        private var strokeWidthPx = dpF(7f)

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        fun setStrokeColor(color: Int) {
            activeColor = color
        }

        fun setStrokeWidthDp(widthDp: Float) {
            strokeWidthPx = dpF(widthDp)
        }

        fun setTool(tool: OverlayTool) {
            currentTool = tool
        }

        fun addTextAnnotation(text: String, x: Float, y: Float) {
            items.add(OverlayItem.TextItem(text, x, y, activeColor, dpF(20f)))
            redoItems.clear()
            invalidate()
        }

        fun undoLastStroke() {
            if (items.isNotEmpty()) {
                redoItems.add(items.removeAt(items.lastIndex))
                invalidate()
            }
        }

        fun redoLastStroke() {
            if (redoItems.isNotEmpty()) {
                items.add(redoItems.removeAt(redoItems.lastIndex))
                invalidate()
            }
        }

        fun clearStrokes() {
            items.clear()
            redoItems.clear()
            currentPath = null
            isDrawingShape = false
            invalidate()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val x = event.x
            val y = event.y
            when (currentTool) {
                OverlayTool.TEXT -> {
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        onRequestTextAt(x, y)
                    }
                    return true
                }
                OverlayTool.ERASER -> {
                    if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE) {
                        eraseNear(x, y)
                    }
                    return true
                }
                OverlayTool.LINE, OverlayTool.RECT, OverlayTool.CIRCLE, OverlayTool.ARROW -> {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            shapeStartX = x
                            shapeStartY = y
                            shapeEndX = x
                            shapeEndY = y
                            isDrawingShape = true
                            invalidate()
                        }
                        MotionEvent.ACTION_MOVE -> {
                            shapeEndX = x
                            shapeEndY = y
                            invalidate()
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (isDrawingShape && hypot(shapeEndX - shapeStartX, shapeEndY - shapeStartY) > 10f) {
                                items.add(
                                    OverlayItem.ShapeItem(
                                        tool = currentTool,
                                        startX = shapeStartX,
                                        startY = shapeStartY,
                                        endX = shapeEndX,
                                        endY = shapeEndY,
                                        color = activeColor,
                                        widthPx = strokeWidthPx
                                    )
                                )
                                redoItems.clear()
                            }
                            isDrawingShape = false
                            invalidate()
                        }
                    }
                    return true
                }
                OverlayTool.PEN, OverlayTool.HIGHLIGHTER -> {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            val path = Path().apply { moveTo(x, y) }
                            currentPath = path
                            currentPoints = mutableListOf(x to y)
                            invalidate()
                        }
                        MotionEvent.ACTION_MOVE -> {
                            currentPath?.let { path ->
                                var last = currentPoints.last()
                                for (h in 0 until event.historySize) {
                                    val hx = event.getHistoricalX(h)
                                    val hy = event.getHistoricalY(h)
                                    val midX = (last.first + hx) / 2f
                                    val midY = (last.second + hy) / 2f
                                    path.quadTo(last.first, last.second, midX, midY)
                                    last = hx to hy
                                    currentPoints.add(last)
                                }
                                val midX = (last.first + x) / 2f
                                val midY = (last.second + y) / 2f
                                path.quadTo(last.first, last.second, midX, midY)
                                currentPoints.add(x to y)
                                invalidate()
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            currentPath?.let { path ->
                                path.lineTo(x, y)
                                currentPoints.add(x to y)
                                val isHighlighter = currentTool == OverlayTool.HIGHLIGHTER
                                items.add(
                                    OverlayItem.StrokeItem(
                                        path = path,
                                        points = currentPoints.toList(),
                                        color = activeColor,
                                        widthPx = if (isHighlighter) strokeWidthPx * 2.4f else strokeWidthPx,
                                        alpha = if (isHighlighter) 95 else 255
                                    )
                                )
                                redoItems.clear()
                                currentPath = null
                                invalidate()
                            }
                        }
                    }
                    return true
                }
            }
        }

        private fun eraseNear(x: Float, y: Float) {
            val threshold = dpF(24f)
            val removed = items.removeAll { item ->
                when (item) {
                    is OverlayItem.StrokeItem -> item.points.any { hypot(it.first - x, it.second - y) <= threshold }
                    is OverlayItem.ShapeItem -> {
                        val minX = min(item.startX, item.endX) - threshold
                        val maxX = max(item.startX, item.endX) + threshold
                        val minY = min(item.startY, item.endY) - threshold
                        val maxY = max(item.startY, item.endY) + threshold
                        x in minX..maxX && y in minY..maxY
                    }
                    is OverlayItem.TextItem -> {
                        hypot(item.x - x, item.y - y) <= threshold * 2f
                    }
                }
            }
            if (removed) invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            for (item in items) {
                when (item) {
                    is OverlayItem.StrokeItem -> {
                        paint.color = item.color
                        paint.alpha = item.alpha
                        paint.strokeWidth = item.widthPx
                        canvas.drawPath(item.path, paint)
                    }
                    is OverlayItem.ShapeItem -> {
                        drawShape(
                            canvas, item.tool,
                            item.startX, item.startY, item.endX, item.endY,
                            item.color, item.widthPx
                        )
                    }
                    is OverlayItem.TextItem -> {
                        textPaint.color = item.color
                        textPaint.textSize = item.textSizePx
                        val textW = textPaint.measureText(item.text)
                        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = 0xCC0C0F16.toInt()
                            style = Paint.Style.FILL
                        }
                        val rect = RectF(
                            item.x - dpF(8f),
                            item.y - item.textSizePx - dpF(4f),
                            item.x + textW + dpF(8f),
                            item.y + dpF(6f)
                        )
                        canvas.drawRoundRect(rect, dpF(10f), dpF(10f), bgPaint)
                        canvas.drawText(item.text, item.x, item.y, textPaint)
                    }
                }
            }
            currentPath?.let { path ->
                val isHighlighter = currentTool == OverlayTool.HIGHLIGHTER
                paint.color = activeColor
                paint.alpha = if (isHighlighter) 95 else 255
                paint.strokeWidth = if (isHighlighter) strokeWidthPx * 2.4f else strokeWidthPx
                canvas.drawPath(path, paint)
            }
            if (isDrawingShape) {
                drawShape(
                    canvas, currentTool,
                    shapeStartX, shapeStartY, shapeEndX, shapeEndY,
                    activeColor, strokeWidthPx
                )
            }
        }

        private fun drawShape(
            canvas: Canvas,
            tool: OverlayTool,
            sx: Float,
            sy: Float,
            ex: Float,
            ey: Float,
            color: Int,
            widthPx: Float,
        ) {
            paint.color = color
            paint.alpha = 255
            paint.strokeWidth = widthPx
            when (tool) {
                OverlayTool.LINE -> canvas.drawLine(sx, sy, ex, ey, paint)
                OverlayTool.RECT -> canvas.drawRoundRect(
                    RectF(min(sx, ex), min(sy, ey), max(sx, ex), max(sy, ey)),
                    dpF(8f), dpF(8f), paint
                )
                OverlayTool.CIRCLE -> canvas.drawOval(
                    RectF(min(sx, ex), min(sy, ey), max(sx, ex), max(sy, ey)),
                    paint
                )
                OverlayTool.ARROW -> {
                    canvas.drawLine(sx, sy, ex, ey, paint)
                    val dx = ex - sx
                    val dy = ey - sy
                    val len = hypot(dx, dy)
                    if (len > 8f) {
                        val angle = atan2(dy, dx)
                        val headLen = (widthPx * 3.2f).coerceIn(dpF(14f), len * 0.4f)
                        val spread = (28.0 * PI / 180.0).toFloat()
                        canvas.drawLine(
                            ex, ey,
                            ex - headLen * cos(angle - spread),
                            ey - headLen * sin(angle - spread),
                            paint
                        )
                        canvas.drawLine(
                            ex, ey,
                            ex - headLen * cos(angle + spread),
                            ey - headLen * sin(angle + spread),
                            paint
                        )
                    }
                }
                else -> Unit
            }
        }

        private fun dpF(value: Float): Float {
            return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                resources.displayMetrics
            )
        }
    }
}
