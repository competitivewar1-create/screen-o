package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import com.example.data.DrawingSerializer
import com.example.data.SerializedWhiteboardDraft
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.CanvasWorkspaceMode
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.EraserMode
import com.example.model.PaperSize
import com.example.model.PenStyle
import com.example.model.PersonalizationSettings
import com.example.model.ShapeType
import com.example.util.SvgExporter
import com.example.viewmodel.NotebookViewModel
import com.example.viewmodel.PanDrawViewModel
import com.example.viewmodel.PdfStudioViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceWorkflowTests {

    @Test
    fun drawingStudioAndInfiniteWhiteboard_applyPersonalizationDefaults() {
        val settings = PersonalizationSettings(
            defaultPenStyle = PenStyle.BRUSH,
            defaultPenColorArgb = 0xFF6D5BD0.toInt(),
            defaultPenThickness = 11f,
            defaultPaperTemplate = CanvasStyle.CORNELL,
            autosaveEnabled = false
        )
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1600, 1000))

        vm.openNewDrawingStudio(settings = settings)
        assertEquals(CanvasWorkspaceMode.DRAWING_STUDIO, vm.uiState.value.workspaceMode)
        assertEquals(CanvasStyle.PAPER, vm.uiState.value.canvasStyle)
        assertEquals(PenStyle.BRUSH, vm.uiState.value.activePenStyle)
        assertEquals(11f, vm.uiState.value.penWidth, 0.01f)
        assertEquals(0xFF6D5BD0.toInt(), vm.uiState.value.selectedColor.toArgb())

        vm.openNewWhiteboard(
            settings = settings,
            workspaceMode = CanvasWorkspaceMode.INFINITE_WHITEBOARD
        )
        assertEquals(CanvasWorkspaceMode.INFINITE_WHITEBOARD, vm.uiState.value.workspaceMode)
        assertEquals(CanvasStyle.CORNELL, vm.uiState.value.canvasStyle)
        assertEquals(PenStyle.BRUSH, vm.uiState.value.activePenStyle)
    }

    @Test
    fun stickyNote_createEditDragResizeDelete_andSerializerRoundTrip() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1400, 900))
        vm.openNewWhiteboard()
        vm.selectStickyColor(0xFFD8F3DC.toInt())

        vm.openStickyDraftAt(Offset(200f, 200f))
        assertNotNull(vm.uiState.value.pendingStickyDraft)
        vm.commitStickyDraft("Architecture Milestone", 0xFFD8F3DC.toInt())

        val sticky = vm.uiState.value.elements.single() as DrawingElement.StickyNoteElement
        assertEquals("Architecture Milestone", sticky.text)
        assertEquals(0xFFD8F3DC.toInt(), sticky.colorArgb)
        val initialPos = sticky.position
        val initialW = sticky.widthWorld

        // Tap inside sticky note to start drag move
        assertTrue(vm.onObjectTapOrStartDrag(initialPos + Offset(40f, 40f)))
        vm.onObjectDragDelta(Offset(60f, 35f))
        vm.onObjectDragEnd()
        val moved = vm.uiState.value.elements.single() as DrawingElement.StickyNoteElement
        assertEquals(initialPos + Offset(60f, 35f), moved.position)

        // Drag bottom-right resize handle
        val handle = Offset(moved.position.x + moved.widthWorld, moved.position.y + moved.heightWorld)
        assertTrue(vm.onObjectTapOrStartDrag(handle))
        vm.onObjectDragDelta(Offset(80f, 50f))
        vm.onObjectDragEnd()
        val resized = vm.uiState.value.elements.single() as DrawingElement.StickyNoteElement
        assertTrue(resized.widthWorld > initialW)

        // Serializer round-trip with StickyNote, ImageElement, Connector & Underline
        val connector = DrawingElement.ShapeElement(
            id = 99L,
            layerId = 1L,
            shapeType = ShapeType.CONNECTOR,
            start = Offset(0f, 0f),
            end = Offset(120f, 80f),
            colorArgb = Color.Black.toArgb(),
            strokeWidth = 4f
        )
        val underline = DrawingElement.ShapeElement(
            id = 100L,
            layerId = 1L,
            shapeType = ShapeType.UNDERLINE,
            start = Offset(10f, 50f),
            end = Offset(180f, 50f),
            colorArgb = Color.Red.toArgb(),
            strokeWidth = 5f
        )
        val image = DrawingElement.ImageElement(
            id = 101L,
            layerId = 1L,
            localPath = "/tmp/sample.png",
            position = Offset(300f, 120f),
            widthWorld = 320f,
            heightWorld = 240f
        )
        val draft = SerializedWhiteboardDraft(
            drawingId = null,
            title = "Board RoundTrip",
            canvasStyle = CanvasStyle.DOT_GRID,
            layers = listOf(CanvasLayer(1L, "Main")),
            activeLayerId = 1L,
            elements = listOf(resized, connector, underline, image),
            undoStack = emptyList(),
            redoStack = emptyList(),
            photoPath = null,
            photoOpacity = 1f,
            updatedAt = 9000L
        )
        val decoded = DrawingSerializer.decodeDraft(DrawingSerializer.encodeDraft(draft))
        assertNotNull(decoded)
        assertEquals(4, decoded!!.elements.size)
        assertTrue(decoded.elements[0] is DrawingElement.StickyNoteElement)
        assertEquals(ShapeType.CONNECTOR, (decoded.elements[1] as DrawingElement.ShapeElement).shapeType)
        assertEquals(ShapeType.UNDERLINE, (decoded.elements[2] as DrawingElement.ShapeElement).shapeType)
        assertTrue(decoded.elements[3] is DrawingElement.ImageElement)

        // Delete selected sticky note and verify undo restores it
        vm.deleteSelectedObject()
        assertTrue(vm.uiState.value.elements.isEmpty())
        vm.undo()
        assertEquals(1, vm.uiState.value.elements.size)
    }

    @Test
    fun svgExporter_generatesValidSvgWithAllStudioElements() {
        val stroke = DrawingElement.InkStroke(
            id = 1L,
            layerId = 1L,
            points = listOf(Offset(0f, 0f), Offset(50f, 40f), Offset(100f, 20f)),
            colorArgb = 0xFF6D5BD0.toInt(),
            strokeWidth = 6f,
            pointPressures = listOf(0.4f, 0.8f, 0.6f)
        )
        val connector = DrawingElement.ShapeElement(
            id = 2L,
            layerId = 1L,
            shapeType = ShapeType.CONNECTOR,
            start = Offset(20f, 30f),
            end = Offset(220f, 140f),
            colorArgb = 0xFF1F1E24.toInt(),
            strokeWidth = 4f
        )
        val sticky = DrawingElement.StickyNoteElement(
            id = 3L,
            layerId = 1L,
            text = "Key Idea",
            position = Offset(120f, 60f),
            colorArgb = 0xFFFFF3B0.toInt()
        )
        val svg = SvgExporter.generateSvgDocument(
            title = "Studio Export",
            canvasStyle = CanvasStyle.PAPER,
            paperSize = PaperSize.INFINITE,
            layers = listOf(CanvasLayer(1L, "Layer 1")),
            elements = listOf(stroke, connector, sticky)
        )
        assertTrue(svg.contains("<svg"))
        assertTrue(svg.contains("Studio Export"))
        assertTrue(svg.contains("<path"))
        assertTrue(svg.contains("Key Idea"))
        assertTrue(svg.contains("</svg>"))
    }

    @Test
    fun notebookViewModel_drawEraseUndoRedo_andPdfUnderlineTool() {
        val nbVm = NotebookViewModel()
        nbVm.onViewportSized(IntSize(1200, 900))
        nbVm.selectPenStyle(PenStyle.FOUNTAIN)
        nbVm.selectColor(Color(0xFF6D5BD0))
        nbVm.updateStrokeWidth(10f)

        nbVm.startStrokeOrErase(Offset(10f, 10f))
        nbVm.updateStrokeBatch(listOf(Offset(50f, 10f), Offset(90f, 10f)))
        nbVm.finishStrokeOrErase()
        assertEquals(1, nbVm.uiState.value.elements.size)
        assertEquals(PenStyle.FOUNTAIN, (nbVm.uiState.value.elements.single() as DrawingElement.InkStroke).penStyle)

        nbVm.selectEraserMode(EraserMode.STROKE)
        nbVm.startStrokeOrErase(Offset(50f, 10f))
        nbVm.finishStrokeOrErase()
        assertTrue(nbVm.uiState.value.elements.isEmpty())

        nbVm.undo()
        assertEquals(1, nbVm.uiState.value.elements.size)
        nbVm.redo()
        assertTrue(nbVm.uiState.value.elements.isEmpty())

        val pdfVm = PdfStudioViewModel()
        pdfVm.selectUnderlineTool()
        assertEquals(DrawingTool.SHAPE, pdfVm.uiState.value.activeTool)
        assertEquals(ShapeType.UNDERLINE, pdfVm.uiState.value.activeShape)
        assertFalse(pdfVm.uiState.value.shapeFilled)
        assertNull(pdfVm.uiState.value.documentId)
    }
}
