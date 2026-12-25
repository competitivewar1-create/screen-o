package com.example.ui.ssc

import androidx.compose.ui.graphics.Color
import com.example.data.ssc.SscSubject

data class SscSubjectVisual(
    val glyph: String,
    val start: Color,
    val end: Color,
    val badge: String? = null,
)

private val editorialStart = Color(0xFF1E1C19)
private val editorialEnd = Color(0xFF141311)
private val editorialWarmStart = Color(0xFF281A13)
private val editorialWarmEnd = Color(0xFF161311)

private val subjectVisuals = mapOf(
    0 to SscSubjectVisual("01", editorialStart, editorialEnd),
    1 to SscSubjectVisual("02", editorialStart, editorialEnd),
    2 to SscSubjectVisual("03", editorialStart, editorialEnd),
    3 to SscSubjectVisual("04", editorialStart, editorialEnd),
    4 to SscSubjectVisual("05", editorialStart, editorialEnd),
    5 to SscSubjectVisual("06", editorialStart, editorialEnd),
    6 to SscSubjectVisual("07", editorialStart, editorialEnd),
    7 to SscSubjectVisual("08", editorialWarmStart, editorialWarmEnd, "PYQ"),
    8 to SscSubjectVisual("09", editorialWarmStart, editorialWarmEnd, "2026"),
    18 to SscSubjectVisual("19", editorialWarmStart, editorialWarmEnd, "NEW"),
    9 to SscSubjectVisual("10", editorialStart, editorialEnd),
    10 to SscSubjectVisual("11", editorialStart, editorialEnd),
    11 to SscSubjectVisual("12", editorialStart, editorialEnd),
    12 to SscSubjectVisual("13", editorialStart, editorialEnd),
    13 to SscSubjectVisual("14", editorialStart, editorialEnd),
    14 to SscSubjectVisual("15", editorialStart, editorialEnd),
    15 to SscSubjectVisual("16", editorialStart, editorialEnd),
    16 to SscSubjectVisual("17", editorialStart, editorialEnd),
    17 to SscSubjectVisual("18", editorialStart, editorialEnd),
    19 to SscSubjectVisual("20", editorialWarmStart, editorialWarmEnd, "COMBO"),
)

fun visualForSubject(subject: SscSubject): SscSubjectVisual {
    return subjectVisuals[subject.index]
        ?: SscSubjectVisual(
            glyph = (subject.index + 1).toString().padStart(2, '0'),
            start = editorialStart,
            end = editorialEnd,
        )
}
