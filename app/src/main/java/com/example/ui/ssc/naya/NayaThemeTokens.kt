package com.example.ui.ssc.naya

import androidx.compose.ui.graphics.Color

/**
 * Separate visual token layer for the new Saffron Editorial dark interface.
 * Intentionally independent of the legacy UI theme colors and cards.
 */
object NayaTokens {
    val Bg = Color(0xFF0D0D0C)          // Matte obsidian charcoal
    val Surface = Color(0xFF161513)     // Subtle elevated editorial surface
    val SurfacePressed = Color(0xFF211F1C)
    val Hairline = Color(0xFF2A2723)    // Ultra-thin structural rule
    val Ink = Color(0xFFF5EFE4)         // Warm ivory primary text
    val InkMuted = Color(0xFF9F988C)    // Quiet stone secondary text
    val InkFaint = Color(0xFF6E685E)    // Subtle metadata
    val Saffron = Color(0xFFE8723C)     // Single primary accent
    val SaffronInk = Color(0xFF130B07)  // High-contrast ink on saffron CTA
    val Sage = Color(0xFF4AB785)        // Calm success / synced dot
    val Danger = Color(0xFFE3645B)      // Quiet error / wrong indicator
}
