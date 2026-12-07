package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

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

    private lateinit var windowManager: WindowManager
    private var canvasView: OverlayDrawingCanvasView? = null
    private var canvasParams: WindowManager.LayoutParams? = null
    private var controlPill: LinearLayout? = null
    private var controlParams: WindowManager.LayoutParams? = null
    private var toggleButton: TextView? = null
    private var colorDotView: View? = null

    private var isDrawEnabled = true
    private var isInkVisible = true
    private val inkPalette = intArrayOf(
        0xFFFF5A36.toInt(), // Studio Vermilion
        0xFF2563EB.toInt(), // Cobalt Blue
        0xFF059669.toInt(), // Emerald
        0xFFF59E0B.toInt(), // Amber
        0xFF13161D.toInt(), // Ink Black
        0xFFFCFAF6.toInt(), // Chalk White
    )
    private var colorIndex = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundWithNotification()
        attachOverlayViews()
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
        canvasView?.let { runCatching { windowManager.removeView(it) } }
        controlPill?.let { runCatching { windowManager.removeView(it) } }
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

    private fun attachOverlayViews() {
        val drawingView = OverlayDrawingCanvasView(this).apply {
            setStrokeColor(inkPalette[colorIndex])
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

        val pill = buildFloatingControlPill()
        val pParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(96)
        }
        controlPill = pill
        controlParams = pParams
        windowManager.addView(pill, pParams)
    }

    private fun buildFloatingControlPill(): LinearLayout {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                setColor(0xEE13161D.toInt())
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), 0x55FFFFFF)
            }
            elevation = dp(8).toFloat()
        }

        // Draggable grip handle
        val grip = TextView(this).apply {
            text = "⋮⋮"
            setTextColor(0xAAFFFFFF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(4), dp(8), dp(8), dp(8))
            contentDescription = "Drag floating toolbar"
        }
        attachDragTouchListener(grip)
        container.addView(grip)

        // Primary Draw / Pass-Through Toggle Button
        val toggle = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            setOnClickListener { toggleDrawMode() }
        }
        toggleButton = toggle
        updateToggleAppearance()
        container.addView(toggle)

        // Color cycle swatch
        val dot = View(this).apply {
            val size = dp(24)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginStart = dp(8)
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
        container.addView(dot)

        // Undo stroke
        container.addView(
            makeIconButton(android.R.drawable.ic_menu_revert, "Undo stroke") {
                canvasView?.undoLastStroke()
            }
        )

        // Clear overlay ink
        container.addView(
            makeIconButton(android.R.drawable.ic_menu_delete, "Clear overlay strokes") {
                canvasView?.clearStrokes()
            }
        )

        // Toggle visibility of strokes
        container.addView(
            makeIconButton(android.R.drawable.ic_menu_view, "Show or hide overlay ink") {
                isInkVisible = !isInkVisible
                canvasView?.visibility = if (isInkVisible) View.VISIBLE else View.GONE
            }
        )

        // Close overlay service
        container.addView(
            makeIconButton(android.R.drawable.ic_menu_close_clear_cancel, "Close screen overlay") {
                stopSelf()
            }
        )

        return container
    }

    private fun makeIconButton(iconRes: Int, description: String, onClick: () -> Unit): ImageButton {
        return ImageButton(this).apply {
            setImageResource(iconRes)
            setColorFilter(Color.WHITE)
            background = null
            contentDescription = description
            val size = dp(38)
            layoutParams = LinearLayout.LayoutParams(size, size)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setOnClickListener { onClick() }
        }
    }

    private fun toggleDrawMode() {
        isDrawEnabled = !isDrawEnabled
        updateToggleAppearance()
        val view = canvasView ?: return
        val params = canvasParams ?: return
        params.flags = if (isDrawEnabled) {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        windowManager.updateViewLayout(view, params)
    }

    private fun updateToggleAppearance() {
        val toggle = toggleButton ?: return
        if (isDrawEnabled) {
            toggle.text = "DRAW ON"
            toggle.background = GradientDrawable().apply {
                setColor(0xFFFF5A36.toInt())
                cornerRadius = dp(18).toFloat()
            }
        } else {
            toggle.text = "PASS"
            toggle.background = GradientDrawable().apply {
                setColor(0xFF334155.toInt())
                cornerRadius = dp(18).toFloat()
            }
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

    private fun attachDragTouchListener(handle: View) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        handle.setOnTouchListener { _, event ->
            val params = controlParams ?: return@setOnTouchListener false
            val pill = controlPill ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 2 || abs(dy) > 2) {
                        params.x = initialX + dx
                        params.y = initialY + dy
                        windowManager.updateViewLayout(pill, params)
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
}

private class OverlayDrawingCanvasView(context: Context) : View(context) {

    private data class OverlayStroke(
        val path: Path,
        val color: Int,
        val widthPx: Float,
    )

    private val strokes = mutableListOf<OverlayStroke>()
    private var currentPath: Path? = null
    private var lastX = 0f
    private var lastY = 0f
    private var activeColor = 0xFFFF5A36.toInt()
    private val strokeWidthPx = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        4.5f,
        resources.displayMetrics
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = strokeWidthPx
    }

    fun setStrokeColor(color: Int) {
        activeColor = color
    }

    fun undoLastStroke() {
        if (strokes.isNotEmpty()) {
            strokes.removeAt(strokes.lastIndex)
            invalidate()
        }
    }

    fun clearStrokes() {
        strokes.clear()
        currentPath = null
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val path = Path().apply { moveTo(x, y) }
                currentPath = path
                lastX = x
                lastY = y
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                currentPath?.let { path ->
                    val midX = (lastX + x) / 2f
                    val midY = (lastY + y) / 2f
                    path.quadTo(lastX, lastY, midX, midY)
                    lastX = x
                    lastY = y
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                currentPath?.let { path ->
                    path.lineTo(x, y)
                    strokes.add(OverlayStroke(path, activeColor, strokeWidthPx))
                    currentPath = null
                    invalidate()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (stroke in strokes) {
            paint.color = stroke.color
            paint.strokeWidth = stroke.widthPx
            canvas.drawPath(stroke.path, paint)
        }
        currentPath?.let { path ->
            paint.color = activeColor
            paint.strokeWidth = strokeWidthPx
            canvas.drawPath(path, paint)
        }
    }
}
