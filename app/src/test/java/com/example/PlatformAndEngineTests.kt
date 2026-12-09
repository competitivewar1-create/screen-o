package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.data.DrawingSerializer
import com.example.data.FeatureAccessValidator
import com.example.data.LocalFriendRoomRepository
import com.example.data.SerializedWhiteboardDraft
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.LinePattern
import com.example.model.PaperSize
import com.example.model.PenStyle
import com.example.model.ShapeType
import com.example.platform.AiExecutionResult
import com.example.platform.CollaborationRole
import com.example.platform.FeatureFlags
import com.example.platform.FeatureRegistry
import com.example.platform.FeatureStatus
import com.example.platform.LocalOfflineAiService
import com.example.platform.LocalOnlyCloudSyncProvider
import com.example.platform.ModularToolRegistry
import com.example.platform.UnconfiguredCloudAiProvider
import com.example.util.StrokeSmoothing
import com.example.util.SvgExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class PlatformAndEngineTests {

    @Test
    fun offlineMathParser_evaluatesExpressionsAndPercentages() {
        assertEquals("(24 + 16) * 3 = 120", LocalOfflineAiService.solveMathExpression("(24 + 16) * 3"))
        assertEquals("2^8 = 256", LocalOfflineAiService.solveMathExpression("2^8"))
        assertEquals("sqrt(144) = 12", LocalOfflineAiService.solveMathExpression("sqrt(144)"))
        assertEquals("15% of 200 = 30", LocalOfflineAiService.solveMathExpression("15% of 200"))

        val aiRes = LocalOfflineAiService.evaluateMath("(24 + 16) * 3")
        assertTrue(aiRes is AiExecutionResult.Success)
        assertTrue((aiRes as AiExecutionResult.Success).output.contains("120"))
    }

    @Test
    fun offlineSummarizer_andMindMap_produceStructuredOutput() {
        val notes = listOf(
            "Mitochondria produce ATP energy for cellular respiration.",
            "Important: review Krebs cycle steps before exam!",
            "Glycolysis splits glucose inside cytoplasm."
        )
        val summary = LocalOfflineAiService.summarize("Biology Review", notes) as AiExecutionResult.Success
        assertTrue(summary.output.contains("•"))
        assertTrue(summary.detail.contains("Key Topics"))

        val mindMap = LocalOfflineAiService.buildMindMapOutline("Biology Review", notes) as AiExecutionResult.Success
        assertTrue(mindMap.output.contains("Biology Review"))
        assertTrue(mindMap.output.contains("├─") || mindMap.output.contains("└─"))
    }

    @Test
    fun offlineShapeRecognizer_detectsLineAndCircleAndRectangle() {
        val linePoints = (0..10).map { i -> Offset(i * 20f, i * 10f) }
        val lineMatch = LocalOfflineAiService.recognizeDrawnShape(linePoints)
        assertNotNull(lineMatch)
        assertEquals(ShapeType.LINE, lineMatch!!.shapeType)

        val circlePoints = (0..24).map { i ->
            val a = i * (2.0 * Math.PI / 24.0)
            Offset(120f + 80f * cos(a).toFloat(), 120f + 80f * sin(a).toFloat())
        }
        val circleMatch = LocalOfflineAiService.recognizeDrawnShape(circlePoints)
        assertNotNull(circleMatch)
        assertEquals(ShapeType.OVAL, circleMatch!!.shapeType)

        val rectPoints = listOf(
            Offset(0f, 0f), Offset(60f, 0f), Offset(120f, 0f), Offset(180f, 0f),
            Offset(180f, 50f), Offset(180f, 100f), Offset(180f, 140f),
            Offset(120f, 140f), Offset(60f, 140f), Offset(0f, 140f),
            Offset(0f, 90f), Offset(0f, 40f), Offset(2f, 2f)
        )
        val rectMatch = LocalOfflineAiService.recognizeDrawnShape(rectPoints)
        assertNotNull(rectMatch)
        assertEquals(ShapeType.RECTANGLE, rectMatch!!.shapeType)
    }

    @Test
    fun unconfiguredCloudAiProvider_returnsHonestNotConfiguredStatus() {
        val cloud = UnconfiguredCloudAiProvider()
        assertFalse(cloud.isConfigured)
        val res = cloud.summarize("Board", listOf("Test"))
        assertTrue(res is AiExecutionResult.NotConfigured)
    }

    @Test
    fun svgExporter_generatesValidXmlWithGradientsShapesAndEscapedText() {
        val stroke = DrawingElement.InkStroke(
            id = 1L,
            layerId = 1L,
            points = listOf(Offset(0f, 0f), Offset(50f, 40f), Offset(120f, 80f)),
            colorArgb = Color(0xFF0B6E7A).toArgb(),
            gradientEndColorArgb = Color(0xFF8B5CF6).toArgb(),
            strokeWidth = 6f,
            linePattern = LinePattern.DASHED
        )
        val shape = DrawingElement.ShapeElement(
            id = 2L,
            layerId = 1L,
            shapeType = ShapeType.ARROW,
            start = Offset(10f, 10f),
            end = Offset(150f, 10f),
            colorArgb = Color.Red.toArgb(),
            strokeWidth = 4f
        )
        val text = DrawingElement.TextElement(
            id = 3L,
            layerId = 1L,
            text = "E = mc^2 & a < b",
            position = Offset(20f, 90f),
            fontSizeWorld = 24f,
            colorArgb = Color.Black.toArgb()
        )
        val svg = SvgExporter.generateSvgDocument(
            title = "Physics <Notes>",
            canvasStyle = CanvasStyle.PAPER,
            paperSize = PaperSize.A4,
            layers = listOf(CanvasLayer(1L, "Main")),
            elements = listOf(stroke, shape, text)
        )
        assertTrue(svg.contains("<svg xmlns=\"http://www.w3.org/2000/svg\""))
        assertTrue(svg.contains("<linearGradient"))
        assertTrue(svg.contains("url(#grad_0)"))
        assertTrue(svg.contains("E = mc^2 &amp; a &lt; b"))
        assertTrue(svg.contains("</svg>"))
    }

    @Test
    fun strokeSmoothing_chaikinPreservesEndpointsAndExpandsCurve() {
        val raw = listOf(Offset(0f, 0f), Offset(50f, 80f), Offset(100f, 0f))
        val smoothed = StrokeSmoothing.smoothChaikin(raw, iterations = 1)
        assertEquals(raw.first(), smoothed.first())
        assertEquals(raw.last(), smoothed.last())
        assertTrue(smoothed.size > raw.size)

        val lowMul = StrokeSmoothing.pressureWidthMultiplier(0.2f)
        val highMul = StrokeSmoothing.pressureWidthMultiplier(1.0f)
        assertTrue(highMul > lowMul)
    }

    @Test
    fun drawingSerializer_roundTripsGradientInkAndPressures() {
        val stroke = DrawingElement.InkStroke(
            id = 10L,
            layerId = 1L,
            points = listOf(Offset(5f, 10f), Offset(25f, 40f)),
            colorArgb = Color.Blue.toArgb(),
            gradientEndColorArgb = Color.Magenta.toArgb(),
            pointPressures = listOf(0.35f, 0.92f),
            strokeWidth = 9f,
            penStyle = PenStyle.FOUNTAIN
        )
        val draft = SerializedWhiteboardDraft(
            drawingId = 42L,
            title = "Gradient Pressure Board",
            canvasStyle = CanvasStyle.PAPER,
            layers = listOf(CanvasLayer(1L, "Layer 1")),
            activeLayerId = 1L,
            elements = listOf(stroke),
            undoStack = emptyList(),
            redoStack = emptyList(),
            photoPath = null,
            photoOpacity = 1f,
            updatedAt = 123456L
        )
        val decoded = DrawingSerializer.decodeDraft(DrawingSerializer.encodeDraft(draft))
        assertNotNull(decoded)
        val out = decoded!!.elements.single() as DrawingElement.InkStroke
        assertEquals(Color.Magenta.toArgb(), out.gradientEndColorArgb)
        assertEquals(2, out.pointPressures.size)
        assertEquals(0.92f, out.pointPressures[1], 0.01f)
    }

    @Test
    fun featureRegistry_toolRegistry_accessValidator_andCrdtMerge() {
        assertTrue(FeatureRegistry.byStatus(FeatureStatus.IMPLEMENTED).isNotEmpty())
        assertTrue(FeatureRegistry.byStatus(FeatureStatus.EXPERIMENTAL).isNotEmpty())
        assertTrue(FeatureRegistry.byStatus(FeatureStatus.PLANNED_CLOUD).isNotEmpty())
        assertTrue(FeatureRegistry.compatibilityCheck("strokeSmoothingEnabled", FeatureFlags()))

        val freeTools = ModularToolRegistry.filterForTier(isPremium = false)
        val proTools = ModularToolRegistry.filterForTier(isPremium = true)
        assertTrue(proTools.size > freeTools.size)
        assertEquals(15, FeatureAccessValidator.undoLimit(false))
        assertEquals(30, FeatureAccessValidator.undoLimit(true))
        assertFalse(FeatureAccessValidator.canUseCapability("pdf_studio_pro", isPremium = false))
        assertTrue(FeatureAccessValidator.canUseCapability("pdf_studio_pro", isPremium = true))

        val s1 = DrawingElement.InkStroke(1L, 1L, listOf(Offset(0f, 0f), Offset(10f, 10f)), Color.Black.toArgb(), 5f, createdAtMs = 100L)
        val s2Old = DrawingElement.InkStroke(2L, 1L, listOf(Offset(1f, 1f), Offset(9f, 9f)), Color.Black.toArgb(), 5f, createdAtMs = 100L)
        val s2New = DrawingElement.InkStroke(2L, 1L, listOf(Offset(1f, 1f), Offset(20f, 20f)), Color.Red.toArgb(), 5f, createdAtMs = 250L)
        val s3Remote = DrawingElement.InkStroke(3L, 1L, listOf(Offset(5f, 5f), Offset(15f, 15f)), Color.Blue.toArgb(), 5f, createdAtMs = 200L)

        val merged = LocalOnlyCloudSyncProvider.mergeConflictFree(listOf(s1, s2Old), listOf(s2New, s3Remote))
        assertEquals(3, merged.size)
        assertEquals(Color.Red.toArgb(), merged.first { it.id == 2L }.colorArgb)

        val roomRepo = LocalFriendRoomRepository()
        roomRepo.setRole(CollaborationRole.VIEWER)
        assertEquals(CollaborationRole.VIEWER, roomRepo.state.value.role)
    }

    @Test
    fun svgExporter_handlesShortArrowsWithoutCrash() {
        val shortArrow = DrawingElement.ShapeElement(
            id = 1L,
            layerId = 1L,
            shapeType = ShapeType.ARROW,
            start = Offset(10f, 10f),
            end = Offset(16f, 14f), // len ~ 7.2f where len * 0.42f < 18f
            colorArgb = Color.Black.toArgb(),
            strokeWidth = 5f
        )
        val shortDoubleArrow = DrawingElement.ShapeElement(
            id = 2L,
            layerId = 1L,
            shapeType = ShapeType.DOUBLE_ARROW,
            start = Offset(20f, 20f),
            end = Offset(32f, 28f), // len ~ 14.4f
            colorArgb = Color.Blue.toArgb(),
            strokeWidth = 6f
        )
        val svg = SvgExporter.generateSvgDocument(
            title = "Short Arrows",
            canvasStyle = CanvasStyle.PAPER,
            paperSize = PaperSize.A4,
            layers = listOf(CanvasLayer(1L, "Main")),
            elements = listOf(shortArrow, shortDoubleArrow)
        )
        assertTrue(svg.contains("<polyline"))
        assertTrue(svg.contains("</svg>"))
    }
}
