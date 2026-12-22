package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import com.example.data.DrawingSerializer
import com.example.data.SerializedWhiteboardDraft
import com.example.model.AppDestination
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.CaptureKind
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.EraserMode
import com.example.model.FloatingButtonStyle
import com.example.model.LinePattern
import com.example.model.PenStyle
import com.example.model.PersonalizationSettings
import com.example.model.RecordedLessonItem
import com.example.model.SavedPenPreset
import com.example.model.ShapeType
import com.example.model.StylusQuickMenuAction
import com.example.model.ToolbarItemId
import com.example.model.overlayPaperColorOptions
import com.example.viewmodel.DrawingGeometry
import com.example.viewmodel.PanDrawViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ScreenInkFeaturesTest {

    @Test
    fun undoLimit_isUnlockedAt30StepsForAllUsers() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))
        vm.selectTool(DrawingTool.PEN)

        assertEquals(30, vm.currentUndoStepLimit())
        repeat(35) { i ->
            vm.startStrokeOrErase(Offset(i * 10f, 0f))
            vm.updateStrokeBatch(listOf(Offset(i * 10f + 5f, 30f)))
            vm.finishStrokeOrErase()
        }
        assertEquals(30, vm.uiState.value.undoStack.size)
    }

    @Test
    fun pixelEraser_splitsStrokeInsteadOfDeletingWholeStroke() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))
        vm.selectTool(DrawingTool.PEN)
        vm.startStrokeOrErase(Offset(0f, 0f))
        vm.updateStrokeBatch(
            listOf(
                Offset(40f, 0f),
                Offset(80f, 0f),
                Offset(120f, 0f),
                Offset(160f, 0f),
                Offset(200f, 0f)
            )
        )
        vm.finishStrokeOrErase()
        assertEquals(1, vm.uiState.value.elements.size)

        vm.selectTool(DrawingTool.ERASER)
        vm.selectEraserMode(EraserMode.PIXEL)
        vm.updateStrokeWidth(22f)
        vm.startStrokeOrErase(Offset(100f, 0f))
        vm.finishStrokeOrErase()

        assertEquals(2, vm.uiState.value.elements.size)
    }

    @Test
    fun straightenActiveStroke_and15DegreeSnap() {
        val snapped = DrawingGeometry.snap15Degrees(Offset(0f, 0f), Offset(100f, 3f))
        assertTrue(abs(snapped.y) < 1f)

        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))
        vm.selectTool(DrawingTool.PEN)
        vm.startStrokeOrErase(Offset(0f, 0f))
        vm.updateStrokeBatch(listOf(Offset(30f, 12f), Offset(60f, -8f), Offset(120f, 2f)))
        vm.straightenActiveStroke()
        vm.finishStrokeOrErase()

        val shape = vm.uiState.value.elements.single() as DrawingElement.ShapeElement
        assertEquals(ShapeType.LINE, shape.shapeType)
        assertTrue(abs(shape.end.y) < 1f)
    }

    @Test
    fun lassoSelectDuplicateAndDelete() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))
        vm.selectTool(DrawingTool.STICKER)
        vm.selectSticker("⭐")
        vm.startStrokeOrErase(Offset(100f, 100f))
        vm.finishStrokeOrErase()
        assertEquals(1, vm.uiState.value.elements.size)

        vm.selectTool(DrawingTool.LASSO)
        vm.startStrokeOrErase(Offset(50f, 50f))
        vm.updateStrokeBatch(listOf(Offset(150f, 50f), Offset(150f, 150f), Offset(50f, 150f)))
        vm.finishStrokeOrErase()
        assertNotNull(vm.uiState.value.lassoSelection)

        vm.duplicateLassoSelection()
        assertEquals(2, vm.uiState.value.elements.size)

        vm.deleteLassoSelection()
        assertEquals(1, vm.uiState.value.elements.size)
        assertNull(vm.uiState.value.lassoSelection)
    }

    @Test
    fun penPreset_andStickerSerializerRoundTrip() {
        val vm = PanDrawViewModel()
        vm.applyPenPreset(
            SavedPenPreset("custom", "Calli", Color.Magenta.toArgb(), PenStyle.CALLIGRAPHY, LinePattern.DOTTED, 12f)
        )
        assertEquals(PenStyle.CALLIGRAPHY, vm.uiState.value.activePenStyle)
        assertEquals(LinePattern.DOTTED, vm.uiState.value.activeLinePattern)

        val sticker = DrawingElement.StickerElement(1L, 1L, "🔥", Offset(10f, 20f), 48f)
        val stroke = DrawingElement.InkStroke(
            id = 2L,
            layerId = 1L,
            points = listOf(Offset(0f, 0f), Offset(20f, 20f)),
            colorArgb = Color.Cyan.toArgb(),
            strokeWidth = 8f,
            penStyle = PenStyle.FOUNTAIN,
            linePattern = LinePattern.DOTTED
        )
        val draft = SerializedWhiteboardDraft(
            drawingId = null,
            title = "Atelier Test",
            canvasStyle = CanvasStyle.CORNELL,
            layers = listOf(CanvasLayer(1L, "L1")),
            activeLayerId = 1L,
            elements = listOf(sticker, stroke),
            undoStack = emptyList(),
            redoStack = emptyList(),
            photoPath = null,
            photoOpacity = 1f,
            updatedAt = 5000L
        )
        val decoded = DrawingSerializer.decodeDraft(DrawingSerializer.encodeDraft(draft))
        assertNotNull(decoded)
        assertEquals(CanvasStyle.CORNELL, decoded!!.canvasStyle)
        assertEquals("🔥", (decoded.elements[0] as DrawingElement.StickerElement).glyph)
        assertEquals(PenStyle.FOUNTAIN, (decoded.elements[1] as DrawingElement.InkStroke).penStyle)
        assertEquals(LinePattern.DOTTED, (decoded.elements[1] as DrawingElement.InkStroke).linePattern)
    }

    @Test
    fun toolbarHas28Tools_andTransparentSmartDefaults() {
        assertEquals(28, ToolbarItemId.entries.size)
        val defaults = PersonalizationSettings()
        assertEquals(0.78f, defaults.toolbarOpacity, 0.001f)
        assertTrue(defaults.smartAutoFadeToolbar)
        assertFalse(defaults.shrinkToolbarToTwoTools)
        assertFalse(defaults.clearOnSwitchToHand)
        assertEquals(7, defaults.toolbarOrder.size)
    }

    @Test
    fun multiLanguageAutoCorrect_fixesTyposInEnglishHindiSpanishFrenchGerman() {
        assertEquals(
            "The hello world",
            com.example.data.TextAutoCorrector.autoCorrect("teh helo wrld", "en-US")
        )
        assertEquals(
            "नमस्ते धन्यवाद",
            com.example.data.TextAutoCorrector.autoCorrect("नमसत धनयवाद", "hi")
        )
        assertEquals(
            "Hola gracias",
            com.example.data.TextAutoCorrector.autoCorrect("holla grasias", "es")
        )
        assertEquals(
            "Bonjour merci",
            com.example.data.TextAutoCorrector.autoCorrect("bonjur mercii", "fr")
        )
        assertEquals(
            "Hallo danke",
            com.example.data.TextAutoCorrector.autoCorrect("haloo dankke", "de")
        )
    }

    @Test
    fun offlineStrokeRecognizer_detectsClosedLoopAsO() {
        val circle = (0..12).map { i ->
            val angle = i * (2.0 * Math.PI / 12.0)
            Pair(50f + 30f * kotlin.math.cos(angle).toFloat(), 50f + 30f * kotlin.math.sin(angle).toFloat())
        }
        val recognized = com.example.data.HandwritingAutoCorrectEngine.offlineRecognizeStrokes(listOf(circle))
        assertTrue(recognized.isNotEmpty())
    }

    @Test
    fun panDrawViewModel_togglesAutoCorrectAndLanguageTag() {
        val vm = PanDrawViewModel()
        assertFalse(vm.uiState.value.autoCorrectPenEnabled)
        vm.toggleAutoCorrectPen()
        assertTrue(vm.uiState.value.autoCorrectPenEnabled)
        vm.setHandwritingLanguageTag("hi")
        assertEquals("hi", vm.uiState.value.handwritingLanguageTag)
    }

    @Test
    fun stylusPointMenu_defaultsAndActionCatalogAreComplete() {
        val defaults = PersonalizationSettings()
        assertTrue(defaults.penShortcutRingEnabled)
        assertEquals(8, defaults.stylusQuickMenuActions.size)
        assertTrue(StylusQuickMenuAction.TOGGLE_FULLSCREEN in defaults.stylusQuickMenuActions)
        assertTrue(StylusQuickMenuAction.PEN in defaults.stylusQuickMenuActions)
        assertTrue(StylusQuickMenuAction.ERASER in defaults.stylusQuickMenuActions)
        assertEquals(18, StylusQuickMenuAction.entries.size)
        assertEquals(6, defaults.stylusQuickMenuColors.size)
    }

    @Test
    fun overlayPaperColors_andCaptureVaultTypesAreConfigured() {
        val defaults = PersonalizationSettings()
        assertEquals(0xFFFAF8F2.toInt(), defaults.overlayPaperColorArgb)
        assertEquals(0.92f, defaults.overlayPaperAlpha, 0.001f)
        assertTrue(overlayPaperColorOptions.size >= 9)
        assertEquals(
            listOf(CaptureKind.SCREEN, CaptureKind.PAPER),
            CaptureKind.entries.toList()
        )
        assertTrue(AppDestination.CAPTURE_VAULT in AppDestination.entries)
        assertTrue(AppDestination.SCREEN_ANNOTATION in AppDestination.entries)
        assertTrue(AppDestination.HTML_STUDIO in AppDestination.entries)
        assertTrue(AppDestination.SSC_TUTOR in AppDestination.entries)
        assertEquals(10, AppDestination.entries.size)
    }

    @Test
    fun floatingButtonStyles_andUnlimitedToolCustomization_areConfigured() {
        val defaults = PersonalizationSettings()
        assertEquals(6, FloatingButtonStyle.entries.size)
        assertEquals(FloatingButtonStyle.SPLIT_CAPSULE, defaults.floatingButtonStyle)
        assertEquals(54, defaults.floatingButtonSizeDp)
        assertEquals(0.90f, defaults.floatingButtonOpacity, 0.001f)
        assertEquals(0xFF6D5BD0.toInt(), defaults.floatingButtonAccentArgb)
        assertTrue(defaults.floatingButtonShowLabel)
        assertTrue(defaults.floatingButtonEdgeSnap)
        assertTrue(defaults.floatingButtonDoubleTapToggle)
        assertEquals(5, PenStyle.entries.size)
        assertTrue(PenStyle.PENCIL in PenStyle.entries)
    }

    @Test
    fun strokeDynamics_andRecordingModel_areConfigured() {
        val defaults = PersonalizationSettings()
        assertEquals(0.45f, defaults.strokeStabilizerAmount, 0.001f)
        assertEquals(1.0f, defaults.pressureCurveIntensity, 0.001f)
        assertTrue(defaults.autosaveEnabled)
        assertEquals("PNG", defaults.exportDefaultFormat)

        val rec = RecordedLessonItem(
            id = "rec_1",
            title = "Lesson 1",
            filePath = "/tmp/lesson_1.mp4",
            durationMs = 15_000L,
            hasAudio = true,
            createdAt = 12345L
        )
        assertTrue(rec.hasAudio)
        assertEquals(15_000L, rec.durationMs)
    }

    @Test
    fun autoTuck_autoBackup_andSpotlight_areConfigured() {
        val defaults = PersonalizationSettings()
        assertTrue(defaults.autoTuckEdgeHandle)
        assertEquals(com.example.model.AutoBackupFrequency.OFF, defaults.autoBackupFrequency)
        assertEquals(0L, defaults.lastAutoBackupAt)
        assertEquals(24L * 60L * 60L * 1000L, com.example.model.AutoBackupFrequency.DAILY.intervalMs)
        assertEquals(7L * 24L * 60L * 60L * 1000L, com.example.model.AutoBackupFrequency.WEEKLY.intervalMs)
        assertTrue(com.example.overlay.OverlayTool.SPOTLIGHT in com.example.overlay.OverlayTool.entries)

        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))
        vm.zoomTo(2.5f)
        assertEquals(2.5f, vm.uiState.value.zoom, 0.01f)
        vm.resetView()
        assertEquals(1.0f, vm.uiState.value.zoom, 0.01f)
    }

    @Test
    fun githubUpdateChecker_detectsFirstReleaseOverLocalBuild() {
        val firstCiRelease = com.example.model.GitHubReleaseInfo(
            tagName = "v1.2+build1",
            releaseName = "Atelier v1.2 (Build 1)",
            body = "",
            apkDownloadUrl = "https://github.com/user/repo/releases/download/v1.2+build1/app-debug.apk",
            htmlUrl = "https://github.com/user/repo/releases/tag/v1.2+build1",
            buildNumber = com.example.data.GitHubUpdateChecker.extractBuildNumber("v1.2+build1"),
            publishedAt = ""
        )
        assertEquals(1, firstCiRelease.buildNumber)
        assertTrue(
            com.example.data.GitHubUpdateChecker.isRemoteNewer(
                remote = firstCiRelease,
                installedBuildNumber = 0,
                installedVersionName = "1.2"
            )
        )
        assertFalse(
            com.example.data.GitHubUpdateChecker.isRemoteNewer(
                remote = firstCiRelease,
                installedBuildNumber = 1,
                installedVersionName = "1.2"
            )
        )
        assertEquals(
            "octocat/atelier-android",
            com.example.data.GitHubUpdateChecker.cleanRepoSlug("https://github.com/octocat/atelier-android.git/")
        )
    }

    @Test
    fun htmlAiEditEngine_compactsHugeDataAndAppliesIdempotentPatches() {
        val giantDataLine = "const QUIZ_BANK = [" + "{'q':'test'},".repeat(12_000) + "];"
        val bigHtml = """
            <!DOCTYPE html>
            <html>
            <head><title>Quiz</title><style>body{color:#111;}</style></head>
            <body>
            <div id="app"><h1>Welcome</h1></div>
            <script>
            $giantDataLine
            function renderScore() { return 42; }
            </script>
            </body>
            </html>
        """.trimIndent()

        val contextForAi = com.example.ai.HtmlAiEditEngine.buildHtmlContextForAi(
            rawHtml = bigHtml,
            userPrompt = "renderScore ko update karo aur dark timer widget lagao",
            consoleErrors = listOf("[L9] ReferenceError: timer is not defined"),
            maxChars = 12_000
        )
        assertTrue(contextForAi.contains("LARGE_HTML_PATCH_MODE"))
        assertTrue(contextForAi.contains("COMPACTED_DATA_LINE"))
        assertTrue(contextForAi.contains("renderScore"))
        assertTrue(contextForAi.contains("ReferenceError"))
        assertTrue(contextForAi.length <= 12_500)

        // Guard rejects full_rewrite on large HTML
        val blockedRewrite = com.example.ai.HtmlAiEditEngine.applyEditPlan(
            bigHtml,
            com.example.ai.HtmlEditPlan(
                summary = "bad rewrite",
                mode = "full_rewrite",
                fullHtml = "<html><body>tiny</body></html>"
            )
        )
        assertEquals(0, blockedRewrite.appliedCount)
        assertEquals(bigHtml, blockedRewrite.updatedHtml)

        // Patch ops apply cleanly and preserve giant data line
        val plan = com.example.ai.HtmlAiEditEngine.parseEditPlan(
            """
            {
              "summary": "Added neon timer & updated renderScore",
              "mode": "patch_ops",
              "operations": [
                {"type": "inject_style", "idHint": "timer-css", "target": "", "content": "#timer{color:#0f0;}"},
                {"type": "append_body", "idHint": "", "target": "", "content": "<div id='timer'>00:00</div>"},
                {"type": "inject_script", "idHint": "timer-js", "target": "", "content": "console.log('timer v1');"},
                {"type": "replace_exact", "idHint": "", "target": "function renderScore() { return 42; }", "content": "function renderScore() { return 99; }"}
              ]
            }
            """.trimIndent()
        )
        val res1 = com.example.ai.HtmlAiEditEngine.applyEditPlan(bigHtml, plan)
        assertEquals(4, res1.appliedCount)
        assertTrue(res1.failedTargets.isEmpty())
        assertTrue(res1.updatedHtml.contains("QUIZ_BANK"))
        assertTrue(res1.updatedHtml.contains("return 99;"))
        assertTrue(res1.updatedHtml.contains("<style id=\"timer-css\">\n#timer{color:#0f0;}\n</style>"))

        // Idempotent follow-up edit replaces style-id in place instead of duplicating
        val plan2 = com.example.ai.HtmlAiEditEngine.parseEditPlan(
            """
            {
              "summary": "Updated timer color",
              "mode": "patch_ops",
              "operations": [
                {"type": "inject_style", "idHint": "timer-css", "target": "", "content": "#timer{color:#ff0;}"}
              ]
            }
            """.trimIndent()
        )
        val res2 = com.example.ai.HtmlAiEditEngine.applyEditPlan(res1.updatedHtml, plan2)
        assertEquals(1, res2.appliedCount)
        assertFalse(res2.updatedHtml.contains("#timer{color:#0f0;}"))
        assertTrue(res2.updatedHtml.contains("#timer{color:#ff0;}"))
    }
}
