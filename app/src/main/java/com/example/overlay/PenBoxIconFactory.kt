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
import android.widget.LinearLayout
import android.widget.TextView
import com.example.model.LinePattern
import com.example.model.PenStyle
import kotlin.math.cos
import kotlin.math.sin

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

enum class OverlayActionIcon {
    HAND,
    DRAW,
    UNDO,
    REDO,
    PAPER,
    CAPTURE,
    EYE_ON,
    EYE_OFF,
    FLOAT_HUB,
    EXPAND,
    GRIP,
    RESIZE,
    MORE,
    AUTO_TEXT,
    RULER,
    TIMER,
    TRASH,
    CLOSE,
    SPOTLIGHT,
}

/**
 * Generates crisp vector-painted instrument illustrations (Ballpoint, Hexagonal Pencil,
 * Fountain Nib, Calligraphy Chisel, Brush), action glyphs, and live sinuous stroke previews
 * for the Atelier 2.0 floating screen overlay.
 */
object PenBoxIconFactory {

    private const val COBALT = 0xFF1C4ED8.toInt()
    private const val COBALT_BRIGHT = 0xFF6B98FF.toInt()
    private const val TERRACOTTA = 0xFFD94E34.toInt()
    private const val INK_CHARCOAL = 0xFF141619.toInt()

    fun createSlotDrawable(
        context: Context,
        slot: PenBoxSlot,
        accentColor: Int,
        isDark: Boolean,
        sizeDp: Int = 30,
        penStyle: PenStyle = PenStyle.NORMAL,
    ): BitmapDrawable {
        val px = dpToPx(context, sizeDp).coerceAtLeast(36)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val w = px.toFloat()
        val h = px.toFloat()

        when (slot) {
            PenBoxSlot.FAVORITES -> drawStarIcon(canvas, w, h, isDark)
            PenBoxSlot.TEXT_BOX -> drawTextBoxIcon(canvas, w, h, isDark)
            PenBoxSlot.PEN_NIB -> drawPenStyleNib(canvas, w, h, penStyle, accentColor, isDark)
            PenBoxSlot.HIGHLIGHTER_NIB -> drawHighlighterNib(canvas, w, h, accentColor, isDark)
            PenBoxSlot.ERASER_NIB -> drawStudioEraser(canvas, w, h, isDark)
            PenBoxSlot.LASSO_NIB -> drawLassoNib(canvas, w, h, isDark)
            PenBoxSlot.SHAPE_PEN_NIB -> drawShapePenNib(canvas, w, h, accentColor, isDark)
            PenBoxSlot.LASER_PEN_NIB -> drawLaserPenNib(canvas, w, h, accentColor, isDark)
        }
        return BitmapDrawable(context.resources, bmp)
    }

    fun createPenStyleNibDrawable(
        context: Context,
        penStyle: PenStyle,
        inkColor: Int,
        isDark: Boolean,
        sizeDp: Int = 30,
    ): BitmapDrawable {
        val px = dpToPx(context, sizeDp).coerceAtLeast(36)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawPenStyleNib(canvas, px.toFloat(), px.toFloat(), penStyle, inkColor, isDark)
        return BitmapDrawable(context.resources, bmp)
    }

    fun createActionDrawable(
        context: Context,
        icon: OverlayActionIcon,
        tint: Int,
        sizeDp: Int = 20,
    ): BitmapDrawable {
        val px = dpToPx(context, sizeDp).coerceAtLeast(24)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val w = px.toFloat()
        val h = px.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.STROKE
            strokeWidth = w * 0.095f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.FILL
        }

        when (icon) {
            OverlayActionIcon.GRIP -> {
                val r = w * 0.075f
                val xs = floatArrayOf(w * 0.36f, w * 0.64f)
                val ys = floatArrayOf(h * 0.24f, h * 0.50f, h * 0.76f)
                ys.forEach { y -> xs.forEach { x -> c.drawCircle(x, y, r, fill) } }
            }
            OverlayActionIcon.EYE_ON -> {
                val eye = Path().apply {
                    moveTo(w * 0.12f, h * 0.50f)
                    quadTo(w * 0.50f, h * 0.14f, w * 0.88f, h * 0.50f)
                    quadTo(w * 0.50f, h * 0.86f, w * 0.12f, h * 0.50f)
                    close()
                }
                c.drawPath(eye, p)
                c.drawCircle(w * 0.50f, h * 0.50f, w * 0.13f, fill)
            }
            OverlayActionIcon.EYE_OFF -> {
                val eye = Path().apply {
                    moveTo(w * 0.12f, h * 0.50f)
                    quadTo(w * 0.50f, h * 0.18f, w * 0.88f, h * 0.50f)
                    quadTo(w * 0.50f, h * 0.82f, w * 0.12f, h * 0.50f)
                }
                c.drawPath(eye, p)
                c.drawLine(w * 0.20f, h * 0.80f, w * 0.80f, h * 0.20f, p)
            }
            OverlayActionIcon.UNDO -> {
                val arc = Path().apply {
                    moveTo(w * 0.26f, h * 0.42f)
                    lineTo(w * 0.62f, h * 0.42f)
                    cubicTo(w * 0.82f, h * 0.42f, w * 0.82f, h * 0.76f, w * 0.60f, h * 0.76f)
                    lineTo(w * 0.34f, h * 0.76f)
                }
                c.drawPath(arc, p)
                val head = Path().apply {
                    moveTo(w * 0.38f, h * 0.25f)
                    lineTo(w * 0.20f, h * 0.42f)
                    lineTo(w * 0.38f, h * 0.59f)
                }
                c.drawPath(head, p)
            }
            OverlayActionIcon.REDO -> {
                val arc = Path().apply {
                    moveTo(w * 0.74f, h * 0.42f)
                    lineTo(w * 0.38f, h * 0.42f)
                    cubicTo(w * 0.18f, h * 0.42f, w * 0.18f, h * 0.76f, w * 0.40f, h * 0.76f)
                    lineTo(w * 0.66f, h * 0.76f)
                }
                c.drawPath(arc, p)
                val head = Path().apply {
                    moveTo(w * 0.62f, h * 0.25f)
                    lineTo(w * 0.80f, h * 0.42f)
                    lineTo(w * 0.62f, h * 0.59f)
                }
                c.drawPath(head, p)
            }
            OverlayActionIcon.HAND -> {
                // Clean pointer / palm symbol
                c.drawRoundRect(RectF(w * 0.28f, h * 0.44f, w * 0.72f, h * 0.82f), w * 0.18f, w * 0.18f, p)
                c.drawLine(w * 0.35f, h * 0.44f, w * 0.35f, h * 0.22f, p)
                c.drawLine(w * 0.50f, h * 0.42f, w * 0.50f, h * 0.16f, p)
                c.drawLine(w * 0.65f, h * 0.44f, w * 0.65f, h * 0.24f, p)
                c.drawLine(w * 0.28f, h * 0.62f, w * 0.18f, h * 0.48f, p)
            }
            OverlayActionIcon.DRAW -> {
                val body = Path().apply {
                    moveTo(w * 0.22f, h * 0.78f)
                    lineTo(w * 0.28f, h * 0.56f)
                    lineTo(w * 0.68f, h * 0.16f)
                    lineTo(w * 0.84f, h * 0.32f)
                    lineTo(w * 0.44f, h * 0.72f)
                    close()
                }
                c.drawPath(body, p)
                c.drawLine(w * 0.58f, h * 0.26f, w * 0.74f, h * 0.42f, p)
            }
            OverlayActionIcon.CAPTURE -> {
                c.drawRoundRect(RectF(w * 0.14f, h * 0.28f, w * 0.86f, h * 0.80f), w * 0.12f, w * 0.12f, p)
                val top = Path().apply {
                    moveTo(w * 0.34f, h * 0.28f)
                    lineTo(w * 0.40f, h * 0.18f)
                    lineTo(w * 0.60f, h * 0.18f)
                    lineTo(w * 0.66f, h * 0.28f)
                }
                c.drawPath(top, p)
                c.drawCircle(w * 0.50f, h * 0.54f, w * 0.14f, p)
            }
            OverlayActionIcon.PAPER -> {
                val sheet = Path().apply {
                    moveTo(w * 0.24f, h * 0.14f)
                    lineTo(w * 0.60f, h * 0.14f)
                    lineTo(w * 0.76f, h * 0.30f)
                    lineTo(w * 0.76f, h * 0.86f)
                    lineTo(w * 0.24f, h * 0.86f)
                    close()
                }
                c.drawPath(sheet, p)
                c.drawLine(w * 0.36f, h * 0.46f, w * 0.64f, h * 0.46f, p)
                c.drawLine(w * 0.36f, h * 0.62f, w * 0.64f, h * 0.62f, p)
            }
            OverlayActionIcon.FLOAT_HUB -> {
                // Rounded concentric dock / orb emblem
                c.drawCircle(w * 0.50f, h * 0.50f, w * 0.34f, p)
                c.drawCircle(w * 0.50f, h * 0.50f, w * 0.14f, fill)
            }
            OverlayActionIcon.EXPAND -> {
                c.drawLine(w * 0.20f, h * 0.80f, w * 0.42f, h * 0.58f, p)
                c.drawLine(w * 0.20f, h * 0.58f, w * 0.20f, h * 0.80f, p)
                c.drawLine(w * 0.20f, h * 0.80f, w * 0.42f, h * 0.80f, p)
                c.drawLine(w * 0.80f, h * 0.20f, w * 0.58f, h * 0.42f, p)
                c.drawLine(w * 0.58f, h * 0.20f, w * 0.80f, h * 0.20f, p)
                c.drawLine(w * 0.80f, h * 0.20f, w * 0.80f, h * 0.42f, p)
            }
            OverlayActionIcon.RESIZE -> {
                c.drawLine(w * 0.22f, h * 0.50f, w * 0.78f, h * 0.50f, p)
                c.drawLine(w * 0.34f, h * 0.34f, w * 0.18f, h * 0.50f, p)
                c.drawLine(w * 0.34f, h * 0.66f, w * 0.18f, h * 0.50f, p)
                c.drawLine(w * 0.66f, h * 0.34f, w * 0.82f, h * 0.50f, p)
                c.drawLine(w * 0.66f, h * 0.66f, w * 0.82f, h * 0.50f, p)
            }
            OverlayActionIcon.MORE -> {
                val r = w * 0.085f
                c.drawCircle(w * 0.24f, h * 0.50f, r, fill)
                c.drawCircle(w * 0.50f, h * 0.50f, r, fill)
                c.drawCircle(w * 0.76f, h * 0.50f, r, fill)
            }
            OverlayActionIcon.AUTO_TEXT -> {
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = tint
                    textSize = w * 0.44f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                }
                c.drawText("A", w * 0.18f, h * 0.66f, tp)
                val check = Path().apply {
                    moveTo(w * 0.56f, h * 0.56f)
                    lineTo(w * 0.68f, h * 0.70f)
                    lineTo(w * 0.88f, h * 0.36f)
                }
                c.drawPath(check, p)
            }
            OverlayActionIcon.RULER -> {
                c.drawRoundRect(RectF(w * 0.14f, h * 0.34f, w * 0.86f, h * 0.66f), w * 0.08f, w * 0.08f, p)
                c.drawLine(w * 0.32f, h * 0.34f, w * 0.32f, h * 0.50f, p)
                c.drawLine(w * 0.50f, h * 0.34f, w * 0.50f, h * 0.54f, p)
                c.drawLine(w * 0.68f, h * 0.34f, w * 0.68f, h * 0.50f, p)
            }
            OverlayActionIcon.TIMER -> {
                c.drawCircle(w * 0.50f, h * 0.54f, w * 0.30f, p)
                c.drawLine(w * 0.50f, h * 0.54f, w * 0.50f, h * 0.38f, p)
                c.drawLine(w * 0.50f, h * 0.54f, w * 0.64f, h * 0.54f, p)
                c.drawLine(w * 0.40f, h * 0.16f, w * 0.60f, h * 0.16f, p)
            }
            OverlayActionIcon.TRASH -> {
                c.drawLine(w * 0.22f, h * 0.28f, w * 0.78f, h * 0.28f, p)
                c.drawLine(w * 0.38f, h * 0.20f, w * 0.62f, h * 0.20f, p)
                c.drawRoundRect(RectF(w * 0.28f, h * 0.28f, w * 0.72f, h * 0.82f), w * 0.08f, w * 0.08f, p)
                c.drawLine(w * 0.43f, h * 0.42f, w * 0.43f, h * 0.70f, p)
                c.drawLine(w * 0.57f, h * 0.42f, w * 0.57f, h * 0.70f, p)
            }
            OverlayActionIcon.CLOSE -> {
                c.drawLine(w * 0.26f, h * 0.26f, w * 0.74f, h * 0.74f, p)
                c.drawLine(w * 0.74f, h * 0.26f, w * 0.26f, h * 0.74f, p)
            }
            OverlayActionIcon.SPOTLIGHT -> {
                c.drawCircle(w * 0.50f, h * 0.50f, w * 0.34f, p)
                c.drawCircle(w * 0.50f, h * 0.50f, w * 0.14f, fill)
                c.drawLine(w * 0.50f, h * 0.08f, w * 0.50f, h * 0.16f, p)
                c.drawLine(w * 0.50f, h * 0.84f, w * 0.50f, h * 0.92f, p)
                c.drawLine(w * 0.08f, h * 0.50f, w * 0.16f, h * 0.50f, p)
                c.drawLine(w * 0.84f, h * 0.50f, w * 0.92f, h * 0.50f, p)
            }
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
            val x = (cx + r * cos(angle)).toFloat()
            val y = (cy + r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w * 0.068f
            strokeJoin = Paint.Join.ROUND
            color = if (isDark) COBALT_BRIGHT else COBALT
        }
        c.drawPath(path, paint)
    }

    private fun drawTextBoxIcon(c: Canvas, w: Float, h: Float, isDark: Boolean) {
        val rect = RectF(w * 0.18f, h * 0.18f, w * 0.82f, h * 0.82f)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w * 0.06f
            color = if (isDark) 0xFFD2D8E6.toInt() else 0xFF565A63.toInt()
            pathEffect = DashPathEffect(floatArrayOf(w * 0.11f, w * 0.08f), 0f)
        }
        c.drawRoundRect(rect, w * 0.12f, w * 0.12f, border)
        val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.WHITE else INK_CHARCOAL
            textSize = w * 0.44f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fm = tPaint.fontMetrics
        val baseline = h * 0.5f - (fm.ascent + fm.descent) * 0.5f
        c.drawText("T", w * 0.5f, baseline, tPaint)
    }

    private fun drawPenStyleNib(
        c: Canvas,
        w: Float,
        h: Float,
        style: PenStyle,
        accent: Int,
        isDark: Boolean,
    ) {
        when (style) {
            PenStyle.PENCIL -> drawHexagonalPencil(c, w, h, accent, isDark)
            PenStyle.FOUNTAIN -> drawFountainNib(c, w, h, accent, isDark)
            PenStyle.CALLIGRAPHY -> drawCalligraphyChiselNib(c, w, h, accent, isDark)
            PenStyle.BRUSH -> drawBrushNib(c, w, h, accent, isDark)
            PenStyle.NORMAL -> drawBallpointNib(c, w, h, accent, isDark)
        }
    }

    private fun drawHexagonalPencil(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        // Shaved cedar wood cone
        val woodCone = Path().apply {
            moveTo(w * 0.50f, h * 0.07f)
            lineTo(w * 0.31f, h * 0.34f)
            lineTo(w * 0.69f, h * 0.34f)
            close()
        }
        c.drawPath(woodCone, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF3D5A5.toInt() })

        // Sharpened graphite / colored lead point
        val leadColor = if (accent == INK_CHARCOAL || accent == Color.BLACK) {
            if (isDark) 0xFF94A3B8.toInt() else 0xFF272B35.toInt()
        } else {
            accent
        }
        val leadTip = Path().apply {
            moveTo(w * 0.50f, h * 0.06f)
            lineTo(w * 0.42f, h * 0.19f)
            lineTo(w * 0.58f, h * 0.19f)
            close()
        }
        c.drawPath(leadTip, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = leadColor })

        // Scalloped cedar collar into hexagonal yellow body (3 faceted longitudinal planes)
        c.drawRect(w * 0.31f, h * 0.34f, w * 0.43f, h * 0.78f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt() })
        c.drawRect(w * 0.43f, h * 0.34f, w * 0.57f, h * 0.78f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEAB308.toInt() })
        c.drawRect(w * 0.57f, h * 0.34f, w * 0.69f, h * 0.78f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCA8A04.toInt() })

        // Brushed metallic ferrule + Terracotta eraser cap
        c.drawRect(w * 0.30f, h * 0.78f, w * 0.70f, h * 0.85f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCBD5E1.toInt() })
        c.drawRoundRect(
            RectF(w * 0.31f, h * 0.85f, w * 0.69f, h * 0.94f),
            w * 0.08f,
            w * 0.08f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TERRACOTTA }
        )
    }

    private fun drawFountainNib(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        val tip = Path().apply {
            moveTo(w * 0.50f, h * 0.07f)
            lineTo(w * 0.32f, h * 0.42f)
            lineTo(w * 0.68f, h * 0.42f)
            close()
        }
        val metallic = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.32f, 0f, w * 0.68f, 0f,
                intArrayOf(0xFFE2E8F0.toInt(), 0xFF94A3B8.toInt(), 0xFFF8FAFC.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(tip, metallic)

        val slit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E293B.toInt()
            strokeWidth = w * 0.045f
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(w * 0.50f, h * 0.11f, w * 0.50f, h * 0.29f, slit)
        c.drawCircle(w * 0.50f, h * 0.29f, w * 0.048f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E293B.toInt() })

        c.drawRect(w * 0.30f, h * 0.42f, w * 0.70f, h * 0.51f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

        val barrelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.28f, 0f, w * 0.72f, 0f,
                intArrayOf(
                    if (isDark) 0xFF2B3445.toInt() else 0xFFE2E8F0.toInt(),
                    if (isDark) 0xFF475569.toInt() else 0xFFFFFFFF.toInt(),
                    if (isDark) 0xFF1B212D.toInt() else 0xFFCBD5E1.toInt()
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawRoundRect(RectF(w * 0.28f, h * 0.51f, w * 0.72f, h * 0.94f), w * 0.08f, w * 0.08f, barrelPaint)
    }

    private fun drawCalligraphyChiselNib(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        val chisel = Path().apply {
            moveTo(w * 0.35f, h * 0.20f)
            lineTo(w * 0.65f, h * 0.08f)
            lineTo(w * 0.67f, h * 0.42f)
            lineTo(w * 0.33f, h * 0.42f)
            close()
        }
        c.drawPath(chisel, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD97706.toInt() })
        c.drawLine(
            w * 0.50f, h * 0.14f, w * 0.50f, h * 0.32f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1E293B.toInt()
                strokeWidth = w * 0.045f
            }
        )
        c.drawRect(w * 0.30f, h * 0.42f, w * 0.70f, h * 0.52f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        c.drawRoundRect(
            RectF(w * 0.28f, h * 0.52f, w * 0.72f, h * 0.94f),
            w * 0.08f,
            w * 0.08f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFF334155.toInt() else 0xFFF1F5F9.toInt()
            }
        )
    }

    private fun drawBrushNib(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        val bristle = Path().apply {
            moveTo(w * 0.50f, h * 0.07f)
            cubicTo(w * 0.32f, h * 0.22f, w * 0.30f, h * 0.38f, w * 0.34f, h * 0.44f)
            lineTo(w * 0.66f, h * 0.44f)
            cubicTo(w * 0.70f, h * 0.38f, w * 0.68f, h * 0.22f, w * 0.50f, h * 0.07f)
            close()
        }
        c.drawPath(bristle, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        c.drawRect(w * 0.31f, h * 0.44f, w * 0.69f, h * 0.53f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCBD5E1.toInt() })
        c.drawRoundRect(
            RectF(w * 0.29f, h * 0.53f, w * 0.71f, h * 0.94f),
            w * 0.09f,
            w * 0.09f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFF202632.toInt() else 0xFF1E293B.toInt()
            }
        )
    }

    private fun drawBallpointNib(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        val cone = Path().apply {
            moveTo(w * 0.50f, h * 0.09f)
            lineTo(w * 0.36f, h * 0.40f)
            lineTo(w * 0.64f, h * 0.40f)
            close()
        }
        c.drawPath(cone, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCBD5E1.toInt() })
        c.drawCircle(w * 0.50f, h * 0.10f, w * 0.055f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

        c.drawRect(w * 0.32f, h * 0.40f, w * 0.68f, h * 0.54f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        c.drawRoundRect(
            RectF(w * 0.30f, h * 0.54f, w * 0.70f, h * 0.94f),
            w * 0.08f,
            w * 0.08f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFF334155.toInt() else 0xFFE9E4D8.toInt()
            }
        )
    }

    private fun drawHighlighterNib(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        val hiColor = if (accent == INK_CHARCOAL || accent == Color.BLACK) 0xFFFDE047.toInt() else accent
        val chisel = Path().apply {
            moveTo(w * 0.37f, h * 0.16f)
            lineTo(w * 0.63f, h * 0.09f)
            lineTo(w * 0.65f, h * 0.40f)
            lineTo(w * 0.35f, h * 0.40f)
            close()
        }
        val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hiColor }
        c.drawPath(chisel, tipPaint)

        val shoulder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, Color.red(hiColor), Color.green(hiColor), Color.blue(hiColor))
        }
        c.drawRoundRect(RectF(w * 0.31f, h * 0.40f, w * 0.69f, h * 0.52f), w * 0.06f, w * 0.06f, shoulder)

        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF313949.toInt() else 0xFFFFFDF9.toInt()
        }
        c.drawRoundRect(RectF(w * 0.26f, h * 0.52f, w * 0.74f, h * 0.94f), w * 0.08f, w * 0.08f, body)
        c.drawRect(w * 0.26f, h * 0.62f, w * 0.74f, h * 0.72f, tipPaint)
    }

    private fun drawStudioEraser(c: Canvas, w: Float, h: Float, isDark: Boolean) {
        val rubber = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.28f, 0f, w * 0.72f, 0f,
                intArrayOf(TERRACOTTA, 0xFFF27D66.toInt(), 0xFFB83D27.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawRoundRect(RectF(w * 0.28f, h * 0.14f, w * 0.72f, h * 0.54f), w * 0.14f, w * 0.14f, rubber)

        val sleeve = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF2B3445.toInt() else 0xFFE9E4D8.toInt()
        }
        c.drawRoundRect(RectF(w * 0.26f, h * 0.48f, w * 0.74f, h * 0.92f), w * 0.08f, w * 0.08f, sleeve)

        val stripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isDark) COBALT_BRIGHT else COBALT }
        c.drawRect(w * 0.26f, h * 0.48f, w * 0.74f, h * 0.58f, stripe)
    }

    private fun drawLassoNib(c: Canvas, w: Float, h: Float, isDark: Boolean) {
        val penBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF313949.toInt() else 0xFFE9E4D8.toInt()
        }
        val tip = Path().apply {
            moveTo(w * 0.5f, h * 0.12f)
            lineTo(w * 0.34f, h * 0.44f)
            lineTo(w * 0.66f, h * 0.44f)
            close()
        }
        c.drawPath(tip, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF94A3B8.toInt() })
        c.drawRoundRect(RectF(w * 0.29f, h * 0.44f, w * 0.71f, h * 0.94f), w * 0.08f, w * 0.08f, penBody)

        val lassoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w * 0.06f
            color = if (isDark) COBALT_BRIGHT else COBALT
            pathEffect = DashPathEffect(floatArrayOf(w * 0.09f, w * 0.06f), 0f)
        }
        c.drawOval(RectF(w * 0.35f, h * 0.54f, w * 0.65f, h * 0.78f), lassoPaint)
    }

    private fun drawShapePenNib(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        val shapeInk = if (accent == INK_CHARCOAL) TERRACOTTA else accent
        val tip = Path().apply {
            moveTo(w * 0.5f, h * 0.10f)
            lineTo(w * 0.37f, h * 0.42f)
            lineTo(w * 0.63f, h * 0.42f)
            close()
        }
        c.drawPath(tip, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = shapeInk })
        c.drawRoundRect(
            RectF(w * 0.29f, h * 0.44f, w * 0.71f, h * 0.94f),
            w * 0.08f,
            w * 0.08f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFF2B3445.toInt() else 0xFFE9E4D8.toInt()
            }
        )
        val geoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w * 0.055f
            color = shapeInk
        }
        c.drawRect(w * 0.39f, h * 0.57f, w * 0.61f, h * 0.76f, geoPaint)
    }

    private fun drawLaserPenNib(c: Canvas, w: Float, h: Float, accent: Int, isDark: Boolean) {
        val beam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TERRACOTTA
            strokeWidth = w * 0.08f
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(w * 0.5f, h * 0.06f, w * 0.5f, h * 0.32f, beam)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55D94E34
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
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isDark) COBALT_BRIGHT else accent }
        )
    }

    /**
     * Stateful View rendering a live sinuous ink wave inside the overlay Pen Studio popup.
     */
    class LiveStrokePreviewView(
        context: Context,
        private val isDark: Boolean,
        initWidthDp: Float,
        initColor: Int,
        initOpacity: Float,
        initPattern: LinePattern,
        initStyle: PenStyle,
    ) : View(context) {
        private var widthDp = initWidthDp
        private var strokeColor = initColor
        private var strokeOpacity = initOpacity
        private var pattern = initPattern
        private var penStyle = initStyle

        private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        init {
            val pad = dpToPx(context, 8)
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                setColor(if (isDark) 0xFF202632.toInt() else 0xFFFFFDF9.toInt())
                cornerRadius = dpToPx(context, 12).toFloat()
                setStroke(dpToPx(context, 1), if (isDark) 0xFF313949.toInt() else 0xFFD9D2C4.toInt())
            }
        }

        fun update(
            widthDp: Float = this.widthDp,
            colorArgb: Int = this.strokeColor,
            opacity: Float = this.strokeOpacity,
            pattern: LinePattern = this.pattern,
            penStyle: PenStyle = this.penStyle,
        ) {
            this.widthDp = widthDp
            this.strokeColor = colorArgb
            this.strokeOpacity = opacity
            this.pattern = pattern
            this.penStyle = penStyle
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val padX = dpToPx(context, 14).toFloat()
            val startX = padX
            val endX = (width - padX).coerceAtLeast(startX + 40f)
            val midY = height * 0.5f
            val amp = (height * 0.24f).coerceAtLeast(10f)
            val span = endX - startX

            val wave = Path().apply {
                moveTo(startX, midY)
                cubicTo(
                    startX + span * 0.25f, midY - amp,
                    startX + span * 0.25f, midY - amp,
                    startX + span * 0.50f, midY
                )
                cubicTo(
                    startX + span * 0.75f, midY + amp,
                    startX + span * 0.75f, midY + amp,
                    endX, midY
                )
            }

            val density = resources.displayMetrics.density
            val pxWidth = (widthDp * density).coerceIn(2f, height * 0.55f)
            val alpha = (strokeOpacity.coerceIn(0.15f, 1f) * 255).toInt()
            val tinted = Color.argb(alpha, Color.red(strokeColor), Color.green(strokeColor), Color.blue(strokeColor))

            wavePaint.color = tinted
            wavePaint.strokeWidth = when (penStyle) {
                PenStyle.CALLIGRAPHY -> pxWidth * 1.15f
                PenStyle.BRUSH -> pxWidth * 1.25f
                else -> pxWidth
            }
            wavePaint.pathEffect = when (pattern) {
                LinePattern.DASHED -> DashPathEffect(floatArrayOf(pxWidth * 2.2f + 10f, pxWidth * 1.3f + 8f), 0f)
                LinePattern.DOTTED -> DashPathEffect(floatArrayOf(2f, pxWidth * 1.8f + 10f), 0f)
                LinePattern.SOLID -> null
            }
            canvas.drawPath(wave, wavePaint)

            if (penStyle == PenStyle.PENCIL) {
                grainPaint.color = Color.argb((alpha * 0.55f).toInt(), Color.red(strokeColor), Color.green(strokeColor), Color.blue(strokeColor))
                val r = (pxWidth * 0.16f).coerceIn(1.2f, 3.2f)
                for (i in 0..10) {
                    val t = i / 10f
                    val x = startX + span * t
                    val yOff = if (i % 2 == 0) -pxWidth * 0.28f else pxWidth * 0.28f
                    val y = midY - sin(t * Math.PI * 2.0).toFloat() * amp * 0.55f + yOff
                    canvas.drawCircle(x, y, r, grainPaint)
                }
            }
        }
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
        val activeRing = if (isDark) COBALT_BRIGHT else COBALT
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
                setColor(if (isDark) 0xFF202632.toInt() else 0xFFFFFDF9.toInt())
                setStroke(
                    ((if (selected) 2f else 1f) * density).toIntSafe(),
                    if (selected) activeRing else (if (isDark) 0xFF313949.toInt() else 0xFFCBC3B4.toInt())
                )
            }
        }
        val innerPx = (dotRadiusDp * 2f * density).toInt().coerceAtLeast(3)
        val dot = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(innerPx, innerPx)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (isDark) Color.WHITE else INK_CHARCOAL)
            }
        }
        dotBox.addView(dot)
        val lbl = TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            setTextColor(if (selected) activeRing else (if (isDark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt()))
            typeface = Typeface.create(Typeface.MONOSPACE, if (selected) Typeface.BOLD else Typeface.NORMAL)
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
