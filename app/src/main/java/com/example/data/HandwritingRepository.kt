package com.example.data

import android.graphics.Bitmap
import com.example.model.DrawingElement
import com.example.model.HandwritingCandidate
import com.example.model.HandwritingMode
import com.example.model.HandwritingRecognitionResult
import kotlinx.coroutines.delay

/**
 * Abstraction for smart handwriting recognition.
 * Backed by PlaceholderHandwritingRepository when Firebase AI Logic is not enabled.
 */
interface HandwritingRepository {
    suspend fun recognizeHandwriting(
        inkBitmap: Bitmap?,
        strokes: List<DrawingElement.InkStroke>,
        mode: HandwritingMode,
    ): HandwritingRecognitionResult
}

class PlaceholderHandwritingRepository : HandwritingRepository {

    override suspend fun recognizeHandwriting(
        inkBitmap: Bitmap?,
        strokes: List<DrawingElement.InkStroke>,
        mode: HandwritingMode,
    ): HandwritingRecognitionResult {
        delay(350)
        val strokeCount = strokes.size.coerceAtLeast(1)
        val candidates = when (mode) {
            HandwritingMode.STANDARD_TEXT -> listOf(
                HandwritingCandidate(
                    text = "[Sample] Quick Note ($strokeCount strokes)",
                    label = "Primary Match",
                    confidencePercent = 94
                ),
                HandwritingCandidate(
                    text = "[Sample] Action Item: Review Sketch",
                    label = "Alt Phrasing",
                    confidencePercent = 87
                ),
                HandwritingCandidate(
                    text = "[Sample] Meeting Summary",
                    label = "Title Case",
                    confidencePercent = 81
                ),
                HandwritingCandidate(
                    text = "[Sample] Callout Label",
                    label = "Short Label",
                    confidencePercent = 74
                ),
            )
            HandwritingMode.CURSIVE -> listOf(
                HandwritingCandidate(
                    text = "[Sample] Cursive Draft ($strokeCount strokes)",
                    label = "Flow Match",
                    confidencePercent = 92
                ),
                HandwritingCandidate(
                    text = "[Sample] Handwritten Signature Note",
                    label = "Script Alt",
                    confidencePercent = 85
                ),
                HandwritingCandidate(
                    text = "[Sample] Personal Memo",
                    label = "Clean Text",
                    confidencePercent = 79
                ),
                HandwritingCandidate(
                    text = "[Sample] Quick Reminder",
                    label = "Compact",
                    confidencePercent = 72
                ),
            )
            HandwritingMode.MATH_FORMULA -> listOf(
                HandwritingCandidate(
                    text = "[Sample] f(x) = 2x + 5",
                    label = "Algebra",
                    confidencePercent = 93
                ),
                HandwritingCandidate(
                    text = "[Sample] ∑ (n = 1..k) = 42",
                    label = "Series",
                    confidencePercent = 84
                ),
                HandwritingCandidate(
                    text = "[Sample] a² + b² = c²",
                    label = "Equation",
                    confidencePercent = 78
                ),
                HandwritingCandidate(
                    text = "[Sample] Δy / Δx ≈ 1.5",
                    label = "Slope",
                    confidencePercent = 71
                ),
            )
            HandwritingMode.FORMATTED_NOTE -> listOf(
                HandwritingCandidate(
                    text = "[Sample]\n• Key point 1\n• Key point 2",
                    label = "Bullet List",
                    confidencePercent = 95
                ),
                HandwritingCandidate(
                    text = "[Sample] [ ] Follow up on sketch",
                    label = "Checklist",
                    confidencePercent = 88
                ),
                HandwritingCandidate(
                    text = "[Sample] 1. Pan & zoom\n2. Annotate",
                    label = "Numbered",
                    confidencePercent = 80
                ),
                HandwritingCandidate(
                    text = "[Sample] Note: Highlight area",
                    label = "Callout",
                    confidencePercent = 75
                ),
            )
        }

        return HandwritingRecognitionResult(
            mode = mode,
            candidates = candidates,
            isSamplePreview = true,
            notice = "Sample preview options shown — smart cloud handwriting AI requires Firebase."
        )
    }
}
