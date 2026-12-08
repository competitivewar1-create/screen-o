package com.example.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

enum class PenBoxSlot {
    FAVORITES,
    TEXT_BOX,
    PEN_NIB,
    HIGHLIGHTER_NIB,
    ERASER_NIB,
    LASSO_NIB,
    SHAPE_PEN_NIB,
    LASER_PEN_NIB,
}

/**
 * Generates crisp vector-painted nib & tool icons for the translucent Pen Box
 * floating overlay bar, matching a studio fountain pen case aesthetic.
 */
object PenBoxIconFactory {

    fun createSlotDrawable(
        context: Context,
        slot: PenBoxSlot,
        accentColor: Int,
        isDark: Boolean,
        sizeDp: Int = 30,
    ): BitmapDrawable {
        val px = dpToPx(context, sizeDp).coerceAtLeast(36)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val w = px.toFloat()
        val h = px.toFloat()

        when (slot) {
            PenBoxSlot.FAVORITES -> drawStarIcon(canvas, w, h, isDark)
            PenBoxSlot.TEXT_BOX -> drawTextBoxIcon(canvas, w, h, isDark)
            PenBoxSlot.PEN_NIB -> drawPenNib(canvas, w, h, accentColor, isDark)
            PenBoxSlot.HIGHLIGHTER_NIB -> drawHighlighterNib(canvas, w, h, accentColor, isDark)
            PenBoxSlot.ERASER_NIB -> drawPinkEraser(canvas, w, h, isDark)
            PenBoxSlot.LASSO_NIB -> drawLassoNib(canvas, w, h, isDark)
            PenBoxSlot.SHAPE_PEN_NIB -> drawShapePenNib(canvas, w, h, accentColor, isDark)
            PenBoxSlot.LASER_PEN_NIB -> drawLaserPenNib(canvas, w, h, accentColor, isDark)
        }
        return BitmapDrawable(context.resources, bmp)
    }

    private fun drawStarIcon(c: Canvas, w: Float, h: Float, isDark: Boolean) {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val outer = w * 0.34f
        val inner = w * 0.15f
        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outer else inner
            val angle = Math.toRadians((-90 + i * 36).toDouble())
            val x = (cx + r * kotlin.math.cos(angle)).toFloat()
            val y = (cy + r * kotlin.math.sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w * 0.065f
            strokeJoin = Paint.Join.ROUND
            color = if (isDark) 0xFFE2E8F0.toInt() else 0xFF475569.toInt()
        }
        c.drawPath(path, paint)
    }

    private fun drawTextBoxIcon(c: Canvas, w: Float, h: Float, isDark: Boolean) {
        val rect = RectF(w * 0.18f, h * 0.18f, w * 0.82f, h * 0.82f)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w * 0.06f
            color = if (isDark) 0xFFCBD5E1.toInt() else 0xFF334155.toInt()
            pathEffect = DashPathEffect(floatArrayOf(w * 0.11f, w * 0.08f), 0f)
        }
        c.drawRoundRect(rect, w * 0.12f, w * 0.12f, border)
        val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.WHITE else 0xFF0F2433.toInt()
            textSize = w * 0.44f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fm = tPaint.fontMetrics
        val baseline = h * 0.5f - (fm.ascent + fm.descent) * 0.5f
        c.drawText("T", w * 0.5f, baseline, tPaint)
    }

    private fun drawPenNib(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        // Metallic nib tip
        val tip = Path().apply {
            moveTo(w * 0.5f, h * 0.08f)
            lineTo(w * 0.34f, h * 0.42f)
            lineTo(w * 0.66f, h * 0.42f)
            close()
        }
        val silver = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.32f, 0f, w * 0.68f, 0f,
                intArrayOf(0xFFE2E8F0.toInt(), 0xFF94A3B8.toInt(), 0xFFF8FAFC.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(tip, silver)

        // Nib split slit
        val slit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E293B.toInt()
            strokeWidth = w * 0.045f
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(w * 0.5f, h * 0.12f, w * 0.5f, h * 0.28f, slit)

        // Collar ring
        val collar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
        }
        c.drawRect(w * 0.30f, h * 0.42f, w * 0.70f, h * 0.52f, collar)

        // Sleek barrel
        val barrelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.28f, 0f, w * 0.72f, 0f,
                intArrayOf(
                    if (isDark) 0xFF334155.toInt() else 0xFFE2E8F0.toInt(),
                    if (isDark) 0xFF64748B.toInt() else 0xFFFFFFFF.toInt(),
                    if (isDark) 0xFF1E293B.toInt() else 0xFFCBD5E1.toInt()
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawRoundRect(
            RectF(w * 0.28f, h * 0.52f, w * 0.72f, h * 0.94f),
            w * 0.08f,
            w * 0.08f,
            barrelPaint
        )
    }

    private fun drawHighlighterNib(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        val hiColor = if (accent == 0xFF0F2433.toInt() || accent == Color.BLACK) 0xFFFDE047.toInt() else accent
        val chisel = Path().apply {
            moveTo(w * 0.37f, h * 0.16f)
            lineTo(w * 0.63f, h * 0.09f)
            lineTo(w * 0.65f, h * 0.40f)
            lineTo(w * 0.35f, h * 0.40f)
            close()
        }
        val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hiColor }
        c.drawPath(chisel, tipPaint)

        val shoulder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, Color.red(hiColor), Color.green(hiColor), Color.blue(hiColor)) }
        c.drawRoundRect(RectF(w * 0.31f, h * 0.40f, w * 0.69f, h * 0.52f), w * 0.06f, w * 0.06f, shoulder)

        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF475569.toInt() else 0xFFF8FAFC.toInt()
        }
        c.drawRoundRect(RectF(w * 0.26f, h * 0.52f, w * 0.74f, h * 0.94f), w * 0.08f, w * 0.08f, body)
        c.drawRect(w * 0.26f, h * 0.62f, w * 0.74f, h * 0.72f, tipPaint)
    }

    private fun drawPinkEraser(c: Canvas, w: Float, h: Float, isDark: Boolean) {
        val rubber = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.28f, 0f, w * 0.72f, 0f,
                intArrayOf(0xFFF48FB1.toInt(), 0xFFF8BBD0.toInt(), 0xFFEC407A.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawRoundRect(RectF(w * 0.29f, h * 0.14f, w * 0.71f, h * 0.54f), w * 0.14f, w * 0.14f, rubber)

        val sleeve = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFFCBD5E1.toInt() else 0xFFE2E8F0.toInt()
        }
        c.drawRoundRect(RectF(w * 0.27f, h * 0.48f, w * 0.73f, h * 0.92f), w * 0.08f, w * 0.08f, sleeve)

        val stripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0B6E7A.toInt() }
        c.drawRect(w * 0.27f, h * 0.48f, w * 0.73f, h * 0.57f, stripe)
    }

    private fun drawLassoNib(c: Canvas, w: Float, h: Float, isDark: Boolean) {
        val penBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF475569.toInt() else 0xFFE2E8F0.toInt()
        }
        val tip = Path().apply {
            moveTo(w * 0.5f, h * 0.12f)
            lineTo(w * 0.34f, h * 0.44f)
            lineTo(w * 0.66f, h * 0.44f)
            close()
        }
        c.drawPath(tip, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF94A3B8.toInt() })
        c.drawRoundRect(RectF(w * 0.29f, h * 0.44f, w * 0.71f, h * 0.94f), w * 0.08f, w * 0.08f, penBody)

        // Dotted lasso loop badge
        val lassoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w * 0.06f
            color = if (isDark) 0xFF38BDF8.toInt() else 0xFF0284C7.toInt()
            pathEffect = DashPathEffect(floatArrayOf(w * 0.09f, w * 0.06f), 0f)
        }
        c.drawOval(RectF(w * 0.35f, h * 0.54f, w * 0.65f, h * 0.78f), lassoPaint)
    }

    private fun drawShapePenNib(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        val redInk = if (accent == 0xFF0F2433.toInt()) 0xFFDC2626.toInt() else accent
        val tip = Path().apply {
            moveTo(w * 0.5f, h * 0.10f)
            lineTo(w * 0.37f, h * 0.42f)
            lineTo(w * 0.63f, h * 0.42f)
            close()
        }
        c.drawPath(tip, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = redInk })
        c.drawRoundRect(
            RectF(w * 0.29f, h * 0.44f, w * 0.71f, h * 0.94f),
            w * 0.08f,
            w * 0.08f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFF334155.toInt() else 0xFFF1F5F9.toInt()
            }
        )
        // Small geometric badge on barrel
        val geoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w * 0.055f
            color = redInk
        }
        c.drawRect(w * 0.39f, h * 0.57f, w * 0.61f, h * 0.76f, geoPaint)
    }

    private fun drawLaserPenNib(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        // Red laser beam
        val beam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFEF4444.toInt()
            strokeWidth = w * 0.08f
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(w * 0.5f, h * 0.06f, w * 0.5f, h * 0.32f, beam)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55EF4444
            strokeWidth = w * 0.20f
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(w * 0.5f, h * 0.08f, w * 0.5f, h * 0.30f, glow)

        val metallic = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.28f, 0f, w * 0.72f, 0f,
                intArrayOf(0xFF475569.toInt(), 0xFF94A3B8.toInt(), 0xFF1E293B.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawRoundRect(RectF(w * 0.28f, h * 0.34f, w * 0.72f, h * 0.94f), w * 0.09f, w * 0.09f, metallic)
        c.drawRect(
            w * 0.28f, h * 0.50f, w * 0.72f, h * 0.58f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        )
    }

    fun buildThicknessDotButton(
        context: Context,
        label: String,
        dotRadiusDp: Float,
        selected: Boolean,
        isDark: Boolean,
        onClick: () -> Unit,
    ): LinearLayout {
        val density = context.resources.displayMetrics.density
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding((5 * density).toInt(), (3 * density).toInt(), (5 * density).toInt(), (3 * density).toInt())
            contentDescription = "Brush thickness $label"
            setOnClickListener { onClick() }
        }
        val circleSize = (24 * density).toInt()
        val dotBox = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(circleSize, circleSize)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (isDark) 0x33FFFFFF else 0x99FFFFFF.toInt())
                setStroke(
                    ((if (selected) 2f else 1f) * density).toIntSafe(),
                    if (selected) 0xFF0284C7.toInt() else (if (isDark) 0x55FFFFFF else 0x4464748B)
                )
            }
        }
        val innerPx = (dotRadiusDp * 2f * density).toInt().coerceAtLeast(3)
        val dot = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(innerPx, innerPx)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (isDark) Color.WHITE else 0xFF0F2433.toInt())
            }
        }
        dotBox.addView(dot)
        val lbl = TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            setTextColor(if (selected) 0xFF0284C7.toInt() else (if (isDark) 0xFFCBD5E1.toInt() else 0xFF475569.toInt()))
            typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            gravity = Gravity.CENTER
        }
        container.addView(dotBox)
        container.addView(lbl)
        return container
    }

    private fun Float.toIntSafe(): Int = toInt().coerceAtLeast(1)

    fun dpToPx(context: Context, dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).toInt()
}
