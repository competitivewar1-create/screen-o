package com.example

import androidx.compose.ui.geometry.Offset
import com.example.data.DrawingSerializer
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingSerializerTest {

    @Test
    fun encodeAndDecode_preservesLayersStrokesShapesAndText() {
        val layers = listOf(
            CanvasLayer(id = 1L, name = "Base", isVisible = true, isLocked = false, opacity = 1f),
            CanvasLayer(id = 2L, name = "Notes", isVisible = true, isLocked = true, opacity = 0.8f)
        )
        val elements = listOf(
            DrawingElement.InkStroke(
                id = 10L,
                layerId = 1L,
                points = listOf(Offset(1f, 2f), Offset(25f, 40f)),
                colorArgb = 0xFFFF5A36.toInt(),
                strokeWidth = 8f,
                alpha = 0.45f,
                isHighlighter = true
            ),
            DrawingElement.ShapeElement(
                id = 11L,
                layerId = 1L,
                shapeType = ShapeType.ARROW,
                start = Offset(0f, 0f),
                end = Offset(100f, 100f),
                colorArgb = 0xFF38BDF8.toInt(),
                strokeWidth = 6f,
                isFilled = true,
                isDashed = true
            ),
            DrawingElement.TextElement(
                id = 12L,
                layerId = 2L,
                text = "Check Header",
                position = Offset(60f, 80f),
                fontSizeWorld = 34f,
                colorArgb = 0xFFF3F6FA.toInt(),
                hasBackdrop = true
            )
        )

        val json = DrawingSerializer.encode(
            canvasStyle = CanvasStyle.BLUEPRINT,
            layers = layers,
            activeLayerId = 2L,
            elements = elements,
            photoPath = "/tmp/sample.png",
            photoOpacity = 0.75f
        )
        val decoded = DrawingSerializer.decode(json)

        assertEquals(CanvasStyle.BLUEPRINT, decoded.canvasStyle)
        assertEquals(2L, decoded.activeLayerId)
        assertEquals("/tmp/sample.png", decoded.photoPath)
        assertEquals(0.75f, decoded.photoOpacity, 0.001f)
        assertEquals(2, decoded.layers.size)
        assertTrue(decoded.layers[1].isLocked)
        assertEquals(3, decoded.elements.size)

        val ink = decoded.elements[0] as DrawingElement.InkStroke
        assertTrue(ink.isHighlighter)
        assertEquals(2, ink.points.size)

        val shape = decoded.elements[1] as DrawingElement.ShapeElement
        assertEquals(ShapeType.ARROW, shape.shapeType)
        assertTrue(shape.isDashed)

        val text = decoded.elements[2] as DrawingElement.TextElement
        assertEquals("Check Header", text.text)
        assertTrue(text.hasBackdrop)
    }
}
