package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.HandwritingInkStyle
import com.example.model.HandwritingMode
import com.example.model.RecognitionUiState
import com.example.model.ShapeType
import com.example.viewmodel.PanDrawViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PanDrawViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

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

        vm.startStrokeOrErase(Offset(0f, 0f))
        vm.updateStrokeOrErase(Offset(50f, 40f))
        vm.finishStrokeOrErase()

        assertEquals(1, vm.uiState.value.elements.size)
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
    fun eraser_removesIntersectedStrokeAndIsUndoable() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))

        vm.selectShape(ShapeType.LINE)
        vm.startStrokeOrErase(Offset(0f, 0f))
        vm.updateStrokeOrErase(Offset(100f, 0f))
        vm.finishStrokeOrErase()
        assertEquals(1, vm.uiState.value.elements.size)

        vm.selectTool(DrawingTool.ERASER)
        vm.startStrokeOrErase(Offset(50f, 2f))
        vm.finishStrokeOrErase()

        assertEquals(0, vm.uiState.value.elements.size)
        assertTrue(vm.uiState.value.canUndo)

        vm.undo()
        assertEquals(1, vm.uiState.value.elements.size)
        assertTrue(vm.uiState.value.elements.first() is DrawingElement.ShapeElement)
    }

    @Test
    fun handwritingMode_recognitionCandidatesAndApplyToCanvas() = runTest {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))

        vm.selectHandwritingInkStyle(HandwritingInkStyle.FOUNTAIN_NIB)
        vm.selectHandwritingMode(HandwritingMode.MATH_FORMULA)
        assertEquals(DrawingTool.HANDWRITE, vm.uiState.value.activeTool)

        vm.startStrokeOrErase(Offset(10f, 10f))
        vm.updateStrokeOrErase(Offset(80f, 25f))
        vm.finishStrokeOrErase()

        vm.recognizeCurrentInk("Empty")
        advanceUntilIdle()

        val recState = vm.uiState.value.recognitionUiState
        assertTrue(recState is RecognitionUiState.Success)
        val candidates = (recState as RecognitionUiState.Success).result.candidates
        assertEquals(4, candidates.size)
        assertTrue(recState.result.isSamplePreview)

        vm.applyRecognitionCandidate(candidates.first(), replaceInk = true)
        assertEquals(1, vm.uiState.value.elements.size)
        assertTrue(vm.uiState.value.elements.first() is DrawingElement.TextElement)
        assertTrue(vm.uiState.value.recognitionUiState is RecognitionUiState.Idle)
    }
}
