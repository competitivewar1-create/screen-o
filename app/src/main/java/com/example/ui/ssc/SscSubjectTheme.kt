package com.example.ui.ssc

import androidx.compose.ui.graphics.Color
import com.example.data.ssc.SscSubject

data class SscSubjectVisual(
    val glyph: String,
    val start: Color,
    val end: Color,
    val badge: String? = null,
)

private val subjectVisuals = mapOf(
    0 to SscSubjectVisual("📜", Color(0xFF2563EB), Color(0xFF4F46E5)), // Polity
    1 to SscSubjectVisual("🔬", Color(0xFF059669), Color(0xFF0D9488)), // Science
    2 to SscSubjectVisual("🌍", Color(0xFF0284C7), Color(0xFF0891B2)), // Geography
    3 to SscSubjectVisual("🏛️", Color(0xFFD97706), Color(0xFFEA580C)), // History
    4 to SscSubjectVisual("🧠", Color(0xFF7C3AED), Color(0xFF9333EA)), // Static GK
    5 to SscSubjectVisual("🌿", Color(0xFF16A34A), Color(0xFF059669)), // Environment
    6 to SscSubjectVisual("💰", Color(0xFFCA8A04), Color(0xFFD97706)), // Economy
    7 to SscSubjectVisual("🚂", Color(0xFFDC2626), Color(0xFFE11D48), "PYQ"), // NTPC 2025 PYQ
    8 to SscSubjectVisual("📰", Color(0xFF4F46E5), Color(0xFF2563EB), "2026"), // Monthly CA
    18 to SscSubjectVisual("⚡", Color(0xFFEA580C), Color(0xFFE11D48), "NEW"), // RRB NTPC 2026 CA
    9 to SscSubjectVisual("💻", Color(0xFF0369A1), Color(0xFF2563EB)),
    10 to SscSubjectVisual("⚙️", Color(0xFF334155), Color(0xFF0F766E)),
    11 to SscSubjectVisual("🔌", Color(0xFF0284C7), Color(0xFF4F46E5)),
    12 to SscSubjectVisual("📝", Color(0xFF1D4ED8), Color(0xFF3B82F6)),
    13 to SscSubjectVisual("📊", Color(0xFF047857), Color(0xFF10B981)),
    14 to SscSubjectVisual("📽️", Color(0xFFC2410C), Color(0xFFF97316)),
    15 to SscSubjectVisual("🛡️", Color(0xFFBE123C), Color(0xFF7C3AED)),
    16 to SscSubjectVisual("🌐", Color(0xFF0E7490), Color(0xFF0284C7)),
    17 to SscSubjectVisual("📧", Color(0xFF4338CA), Color(0xFF0EA5E9)),
    19 to SscSubjectVisual("🔥", Color(0xFFDC2626), Color(0xFFF97316), "COMBO"),
)

fun visualForSubject(subject: SscSubject): SscSubjectVisual {
    return subjectVisuals[subject.index]
        ?: if (subject.isComp) {
            SscSubjectVisual("💻", Color(0xFF0284C7), Color(0xFF4F46E5))
        } else {
            SscSubjectVisual("📘", Color(0xFF2563EB), Color(0xFF0D9488))
        }
}
