package com.example.util

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs

object StrokeSmoothing {

    /**
     * Smooths polyline points using Chaikin's corner-cutting algorithm while preserving endpoints.
     */
    fun smoothChaikin(points: List<Offset>, iterations: Int = 1): List<Offset> {
        if (points.size < 3 || iterations <= 0) return points
        var current = points
        repeat(iterations.coerceIn(1, 3)) {
            if (current.size < 3) return current
            val out = ArrayList<Offset>(current.size * 2)
            out.add(current.first())
            for (i in 0 until current.lastIndex) {
                val p0 = current[i]
                val p1 = current[i + 1]
                val q = Offset(0.75f * p0.x + 0.25f * p1.x, 0.75f * p0.y + 0.25f * p1.y)
                val r = Offset(0.25f * p0.x + 0.75f * p1.x, 0.25f * p0.y + 0.75f * p1.y)
                out.add(q)
                out.add(r)
            }
            out.add(current.last())
            current = out
        }
        return current
    }

    /**
     * Converts raw pointer pressure (0..1+) into a stroke width multiplier around 0.65x..1.55x.
     */
    fun pressureWidthMultiplier(pressure: Float?): Float {
        if (pressure == null || pressure <= 0f || !pressure.isFinite()) return 1f
        val clamped = pressure.coerceIn(0.15f, 1.35f)
        return (0.65f + (clamped * 0.68f)).coerceIn(0.65f, 1.55f)
    }

    fun segmentStrokeWidth(
        baseWidth: Float,
        pressures: List<Float>,
        index: Int,
        fallbackMultiplier: Float = 1f,
    ): Float {
        if (pressures.isEmpty()) return baseWidth * fallbackMultiplier
        val p = pressures.getOrNull(index) ?: pressures.lastOrNull() ?: return baseWidth * fallbackMultiplier
        val mul = pressureWidthMultiplier(p)
        return (baseWidth * ((mul + fallbackMultiplier) / 2f)).coerceAtLeast(1f)
    }

    fun hasMeaningfulPressureVariation(pressures: List<Float>): Boolean {
        if (pressures.size < 2) return false
        val minP = pressures.minOrNull() ?: return false
        val maxP = pressures.maxOrNull() ?: return false
        return abs(maxP - minP) > 0.06f
    }
}
