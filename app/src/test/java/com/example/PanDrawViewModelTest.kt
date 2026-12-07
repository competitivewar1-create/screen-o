package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import com.example.model.AppDestination
import com.example.model.AppThemeMode
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.ShapeType
import com.example.viewmodel.PanDrawViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PanDrawViewModelTest {

    @Test
    fun viewportInitialization_centersOrigin() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1000, 2000))
        val state = vm.uiState.value
        assertTrue(state.hasInitializedViewport)
        assertEquals(Offset(500f, 1000f), state.panOffset)
        assertEquals(1f, state.zoom, 0.001f)
    }

    @Test
    fun panAndZoom_preservesFocalWorldPoint() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1000, 1000))
        val centroid = Offset(600f, 400f)

        val beforeState = vm.uiState.value
        val worldBefore = (centroid - beforeState.panOffset) / beforeState.zoom

        vm.panAndZoom(centroid = centroid, panDelta = Offset.Zero, zoomFactor = 2f)

        val afterState = vm.uiState.value
        val worldAfter = (centroid - afterState.panOffset) / afterState.zoom

        assertEquals(2f, afterState.zoom, 0.001f)
        assertEquals(worldBefore.x, worldAfter.x, 0.01f)
        assertEquals(worldBefore.y, worldAfter.y, 0.01f)
    }

    @Test
    fun drawStroke_undoAndRedo_restoresCorrectly() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))

        vm.selectTool(DrawingTool.PEN)
        vm.updateStrokeWidth(18f)
        vm.startStrokeOrErase(Offset(0f, 0f))
        vm.updateStrokeBatch(listOf(Offset(25f, 20f), Offset(50f, 40f)))
        vm.finishStrokeOrErase()

        val stroke = vm.uiState.value.elements.single() as DrawingElement.InkStroke
        assertEquals(18f, stroke.strokeWidth, 0.001f)
        assertEquals(3, stroke.points.size)
        assertTrue(vm.uiState.value.canUndo)
        assertFalse(vm.uiState.value.canRedo)

        vm.undo()
        assertEquals(0, vm.uiState.value.elements.size)
        assertFalse(vm.uiState.value.canUndo)
        assertTrue(vm.uiState.value.canRedo)

        vm.redo()
        assertEquals(1, vm.uiState.value.elements.size)
    }

    @Test
    fun highlighterOpacity_andWidth_appliesToNewHighlighterStrokes() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))
        vm.selectTool(DrawingTool.HIGHLIGHTER)
        vm.updateStrokeWidth(42f)
        vm.updateHighlighterOpacity(0.55f)

        vm.startStrokeOrErase(Offset(10f, 10f))
        vm.updateStrokeOrErase(Offset(90f, 10f))
        vm.finishStrokeOrErase()

        val stroke = vm.uiState.value.elements.single() as DrawingElement.InkStroke
        assertTrue(stroke.isHighlighter)
        assertEquals(42f, stroke.strokeWidth, 0.001f)
        assertEquals(0.55f, stroke.alpha, 0.001f)
    }

    @Test
    fun customColorAndInkOpacity_updatesRecentColorsAndAppliesToPen() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))
        val customMagenta = Color(0xFFE040FB)

        vm.selectColor(customMagenta)
        vm.updateInkOpacity(0.75f)
        assertEquals(customMagenta, vm.uiState.value.recentColors.first())

        vm.startStrokeOrErase(Offset(0f, 0f))
        vm.updateStrokeOrErase(Offset(60f, 60f))
        vm.finishStrokeOrErase()

        val stroke = vm.uiState.value.elements.single() as DrawingElement.InkStroke
        assertEquals(0.75f, stroke.alpha, 0.001f)
    }

    @Test
    fun textAnnotation_createEditAndErase_worksWithUndo() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))
        vm.selectTool(DrawingTool.TEXT)
        vm.selectColor(Color.Cyan)

        vm.openTextDraftAt(Offset(100f, 120f))
        assertNotNull(vm.uiState.value.pendingTextDraft)

        vm.commitTextDraft(text = "Bug here", fontSize = 32f, hasBackdrop = true)
        assertNull(vm.uiState.value.pendingTextDraft)
        assertEquals(1, vm.uiState.value.elements.size)

        // Tap inside existing text edits it
        vm.openTextDraftAt(Offset(120f, 110f))
        val editDraft = vm.uiState.value.pendingTextDraft
        assertNotNull(editDraft?.editingElementId)
        vm.commitTextDraft(text = "Fixed here", fontSize = 36f, hasBackdrop = false)

        val updated = vm.uiState.value.elements.single() as DrawingElement.TextElement
        assertEquals("Fixed here", updated.text)
        assertEquals(36f, updated.fontSizeWorld, 0.01f)
        assertFalse(updated.hasBackdrop)

        // Eraser removes text element cleanly
        vm.selectTool(DrawingTool.ERASER)
        vm.updateStrokeWidth(48f)
        assertEquals(48f, vm.uiState.value.eraserWidth, 0.001f)
        vm.startStrokeOrErase(Offset(120f, 110f))
        vm.finishStrokeOrErase()
        assertEquals(0, vm.uiState.value.elements.size)

        vm.undo()
        assertEquals(1, vm.uiState.value.elements.size)
    }

    @Test
    fun canvasLock_andVisibilityAndMinimize_togglesWork() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))

        vm.toggleCanvasLocked()
        assertTrue(vm.uiState.value.isCanvasLocked)
        var lockedCalled = false
        vm.startStrokeOrErase(Offset(0f, 0f)) { lockedCalled = true }
        assertTrue(lockedCalled)
        assertEquals(0, vm.uiState.value.elements.size)

        vm.toggleCanvasLocked()
        assertFalse(vm.uiState.value.isCanvasLocked)

        assertTrue(vm.uiState.value.isDrawingVisible)
        vm.toggleDrawingVisible()
        assertFalse(vm.uiState.value.isDrawingVisible)

        assertFalse(vm.uiState.value.isToolbarMinimized)
        vm.toggleToolbarMinimized()
        assertTrue(vm.uiState.value.isToolbarMinimized)

        vm.openNewWhiteboard()
        assertEquals(AppDestination.WHITEBOARD, vm.uiState.value.currentDestination)
        vm.navigateToHome()
        assertEquals(AppDestination.HOME, vm.uiState.value.currentDestination)
    }

    @Test
    fun shapes_allVariantsAndAspectLock_workProperly() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1600, 1200))

        // Line, Oval, Arrow, Double Arrow
        val shapes = listOf(
            ShapeType.LINE,
            ShapeType.RECTANGLE,
            ShapeType.OVAL,
            ShapeType.ARROW,
            ShapeType.DOUBLE_ARROW
        )
        shapes.forEachIndexed { idx, shape ->
            vm.selectShape(shape)
            vm.startStrokeOrErase(Offset(idx * 200f, 0f))
            vm.updateStrokeOrErase(Offset(idx * 200f + 90f, 50f))
            vm.finishStrokeOrErase()
        }
        assertEquals(shapes.size, vm.uiState.value.elements.size)

        // Test 1:1 aspect lock on Circle (Oval)
        vm.toggleShapeAspectLocked()
        assertTrue(vm.uiState.value.shapeAspectLocked)
        vm.selectShape(ShapeType.OVAL)
        vm.startStrokeOrErase(Offset(10f, 20f))
        vm.updateStrokeOrErase(Offset(90f, 50f)) // dx=80, dy=30 -> side=80 -> end=(90, 100)
        vm.finishStrokeOrErase()

        val circle = vm.uiState.value.elements.last() as DrawingElement.ShapeElement
        assertEquals(ShapeType.OVAL, circle.shapeType)
        assertEquals(Offset(90f, 100f), circle.end)
    }

    @Test
    fun eraser_andHardwareStylusEraser_removeShapesAndAreUndoable() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))

        vm.selectShape(ShapeType.LINE)
        vm.startStrokeOrErase(Offset(0f, 0f))
        vm.updateStrokeOrErase(Offset(100f, 0f))
        vm.finishStrokeOrErase()
        assertEquals(1, vm.uiState.value.elements.size)

        // Keep PEN active while using hardware stylus eraser
        vm.selectTool(DrawingTool.PEN)
        vm.stylusEraseStart(Offset(50f, 2f))
        vm.stylusEraseFinish()

        assertEquals(0, vm.uiState.value.elements.size)
        assertTrue(vm.uiState.value.canUndo)

        vm.undo()
        assertEquals(1, vm.uiState.value.elements.size)
        assertTrue(vm.uiState.value.elements.first() is DrawingElement.ShapeElement)
    }

    @Test
    fun clearAllInk_removesAllElementsAndSupportsUndo() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))

        vm.startStrokeOrErase(Offset(0f, 0f))
        vm.updateStrokeOrErase(Offset(40f, 40f))
        vm.finishStrokeOrErase()
        vm.selectShape(ShapeType.ARROW)
        vm.startStrokeOrErase(Offset(50f, 50f))
        vm.updateStrokeOrErase(Offset(150f, 90f))
        vm.finishStrokeOrErase()
        assertEquals(2, vm.uiState.value.elements.size)

        vm.clearAllInk()
        assertEquals(0, vm.uiState.value.elements.size)
        assertTrue(vm.uiState.value.canUndo)

        vm.undo()
        assertEquals(2, vm.uiState.value.elements.size)
    }

    @Test
    fun themeMode_switchesAndPreservesAcrossNewWhiteboard() {
        val vm = PanDrawViewModel()
        vm.setThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, vm.uiState.value.themeMode)

        vm.openNewWhiteboard()
        assertEquals(AppThemeMode.LIGHT, vm.uiState.value.themeMode)

        vm.setThemeMode(AppThemeMode.SYSTEM)
        assertEquals(AppThemeMode.SYSTEM, vm.uiState.value.themeMode)
    }

    @Test
    fun layers_lockedLayerBlocksDrawing_andSnapToGridAlignsShapes() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))

        vm.addLayer()
        val layer2Id = vm.uiState.value.activeLayerId
        assertEquals(2, vm.uiState.value.layers.size)

        vm.toggleLayerLock(layer2Id)
        var lockedTriggered = false
        vm.startStrokeOrErase(Offset(10f, 10f)) { lockedTriggered = true }
        assertTrue(lockedTriggered)
        assertEquals(0, vm.uiState.value.elements.size)

        vm.toggleLayerLock(layer2Id)
        vm.toggleSnapToGrid()
        vm.toggleShapeFilled()
        vm.selectShape(ShapeType.RECTANGLE)
        vm.startStrokeOrErase(Offset(11f, 13f))
        vm.updateStrokeOrErase(Offset(97f, 71f))
        vm.finishStrokeOrErase()

        val shape = vm.uiState.value.elements.first() as DrawingElement.ShapeElement
        assertEquals(layer2Id, shape.layerId)
        assertTrue(shape.isFilled)
        assertEquals(Offset(0f, 24f), shape.start)
        assertEquals(Offset(96f, 72f), shape.end)
    }
}
