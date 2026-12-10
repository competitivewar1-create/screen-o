package com.example.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Interactive full-screen region crop overlay so users can drag-select any area
 * of the screen or paper to save into the Capture Vault / PDF / Whiteboard.
 */
class RegionCropOverlayView(
    context: Context,
    private val onConfirmCrop: (Rect) -> Unit,
    private val onCancel: () -> Unit,
) : FrameLayout(context) {

    private val metrics = resources.displayMetrics
    private val screenW = metrics.widthPixels.coerceAtLeast(320).toFloat()
    private val screenH = metrics.heightPixels.coerceAtLeast(320).toFloat()

    private val cropRect = RectF(
        screenW * 0.12f,
        screenH * 0.22f,
        screenW * 0.88f,
        screenH * 0.68f,
    )

    private val scrimPaint = Paint().apply {
        color = 0x88040C14.toInt()
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF14B8A6.toInt()
        style = Paint.Style.STROKE
        strokeWidth = dpF(2.5f)
    }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xDD0F172A.toInt()
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dpF(12f)
        typeface = Typeface.DEFAULT_BOLD
    }

    private enum class DragMode { NONE, MOVE, NEW_RECT }

    private var dragMode = DragMode.NONE
    private var lastX = 0f
    private var lastY = 0f
    private var startX = 0f
    private var startY = 0f

    private val selectionView = object : View(context) {
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            // Scrim outside crop rectangle (API-safe 4-strip draw)
            canvas.drawRect(0f, 0f, width.toFloat(), cropRect.top, scrimPaint)
            canvas.drawRect(0f, cropRect.bottom, width.toFloat(), height.toFloat(), scrimPaint)
            canvas.drawRect(0f, cropRect.top, cropRect.left, cropRect.bottom, scrimPaint)
            canvas.drawRect(cropRect.right, cropRect.top, width.toFloat(), cropRect.bottom, scrimPaint)

            canvas.drawRect(cropRect, borderPaint)

            val handleR = dpF(6f)
            listOf(
                cropRect.left to cropRect.top,
                cropRect.right to cropRect.top,
                cropRect.left to cropRect.bottom,
                cropRect.right to cropRect.bottom,
            ).forEach { (hx, hy) ->
                canvas.drawCircle(hx, hy, handleR, handlePaint)
                canvas.drawCircle(hx, hy, handleR, borderPaint)
            }

            val label = "Drag to select region • ${cropRect.width().roundToInt()}×${cropRect.height().roundToInt()}"
            val tw = textPaint.measureText(label)
            val bx = cropRect.left.coerceIn(dpF(12f), max(dpF(12f), width - tw - dpF(36f)))
            val by = (cropRect.top - dpF(32f)).coerceAtLeast(dpF(40f))
            canvas.drawRoundRect(
                RectF(bx, by, bx + tw + dpF(20f), by + dpF(24f)),
                dpF(12f),
                dpF(12f),
                badgePaint
            )
            canvas.drawText(label, bx + dpF(10f), by + dpF(16f), textPaint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val x = event.x.coerceIn(0f, width.toFloat())
            val y = event.y.coerceIn(0f, height.toFloat())
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = x
                    startY = y
                    lastX = x
                    lastY = y
                    dragMode = if (cropRect.contains(x, y)) DragMode.MOVE else DragMode.NEW_RECT
                    if (dragMode == DragMode.NEW_RECT) {
                        cropRect.set(x, y, x + dpF(48f), y + dpF(48f))
                    }
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    when (dragMode) {
                        DragMode.MOVE -> {
                            val dx = x - lastX
                            val dy = y - lastY
                            val w = cropRect.width()
                            val h = cropRect.height()
                            val nextLeft = (cropRect.left + dx).coerceIn(0f, max(0f, width - w))
                            val nextTop = (cropRect.top + dy).coerceIn(0f, max(0f, height - h))
                            cropRect.set(nextLeft, nextTop, nextLeft + w, nextTop + h)
                            lastX = x
                            lastY = y
                        }
                        DragMode.NEW_RECT -> {
                            val l = min(startX, x)
                            val t = min(startY, y)
                            val r = max(startX, x).coerceAtLeast(l + dpF(48f)).coerceAtMost(width.toFloat())
                            val b = max(startY, y).coerceAtLeast(t + dpF(48f)).coerceAtMost(height.toFloat())
                            cropRect.set(l, t, r, b)
                        }
                        DragMode.NONE -> Unit
                    }
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragMode = DragMode.NONE
                    invalidate()
                    return true
                }
            }
            return false
        }
    }

    init {
        addView(
            selectionView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )

        val actionBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(0xEE0F172A.toInt())
                cornerRadius = dpF(24f)
                setStroke(dp(1), 0xFF14B8A6.toInt())
            }
            elevation = dpF(12f)
        }

        fun pillBtn(label: String, bgColor: Int, onClick: () -> Unit): TextView = TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(8), dp(14), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = dpF(16f)
            }
            setOnClickListener { onClick() }
        }

        actionBar.addView(pillBtn("✕ Cancel", 0xFF475569.toInt()) { onCancel() })
        actionBar.addView(pillBtn("✂ Crop & Save", 0xFF0B6E7A.toInt()) {
            val l = cropRect.left.roundToInt().coerceIn(0, screenW.toInt() - 32)
            val t = cropRect.top.roundToInt().coerceIn(0, screenH.toInt() - 32)
            val r = cropRect.right.roundToInt().coerceIn(l + 32, screenW.toInt())
            val b = cropRect.bottom.roundToInt().coerceIn(t + 32, screenH.toInt())
            onConfirmCrop(Rect(l, t, r, b))
        })

        addView(
            actionBar,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(42)
            }
        )
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        v.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun dpF(v: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        v,
        resources.displayMetrics
    )
}
