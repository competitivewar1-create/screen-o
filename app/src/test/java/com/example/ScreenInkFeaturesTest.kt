package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import com.example.data.DrawingSerializer
import com.example.data.LocalFriendRoomRepository
import com.example.data.SerializedWhiteboardDraft
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.EraserMode
import com.example.model.LinePattern
import com.example.model.PenStyle
import com.example.model.SavedPenPreset
import com.example.model.ShapeType
import com.example.viewmodel.DrawingGeometry
import com.example.viewmodel.PanDrawViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ScreenInkFeaturesTest {

    @Test
    fun undoLimit_is15FreeAnd30Premium() {
        val vm = PanDrawViewModel()
        vm.onViewportSized(IntSize(1080, 1920))
        vm.selectTool(DrawingTool.PEN)

        vm.setPremiumEntitlement(false)
        assertEquals(15, vm.currentUndoStepLimit())
        repeat(20) { i ->
            vm.startStrokeOrErase(Offset(i * 10f, 0f))
            vm.updateStrokeBatch(listOf(Offset(i * 10f + 5f, 30f)))
            vm.finishStrokeOrErase()
        }
        assertEquals(15, vm.uiState.value.undoStack.size)

        vm.setPremiumEntitlement(true)
        assertEquals(30, vm.currentUndoStepLimit())
        repeat(20) { i ->
            vm.startStrokeOrErase(Offset(i * 10f, 100f))
            vm.updateStrokeBatch(listOf(Offset(i * 10f + 5f, 130f)))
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
            title = "ScreenInk Test",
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
    fun friendRoomRepository_gatesHostingToPremium_andSyncsDrawingsOnly() {
        val repo = LocalFriendRoomRepository()
        val freeAttempt = repo.hostRoom(isPremium = false)
        assertTrue(freeAttempt.isFailure)
        assertNotNull(freeAttempt.exceptionOrNull())

        val code = repo.hostRoom(isPremium = true).getOrThrow()
        assertEquals(6, code.length)
        assertTrue(repo.state.value.isHost)

        repo.addLocalElement(
            DrawingElement.InkStroke(
                id = 1L,
                layerId = 1L,
                points = listOf(Offset(0f, 0f), Offset(100f, 100f)),
                colorArgb = Color.Black.toArgb(),
                strokeWidth = 6f
            )
        )
        assertEquals(1, repo.state.value.sharedElements.size)

        val exported = repo.exportRoomSnapshotJson()
        repo.clearRoom()
        assertEquals(0, repo.state.value.sharedElements.size)

        assertTrue(repo.importRoomSnapshotJson(exported))
        assertEquals(1, repo.state.value.sharedElements.size)
    }

    @Test
    fun promoCodeFree10_validatesCaseInsensitively() {
        assertTrue(com.example.data.LocalBillingRepository.isPromoCodeValid("free10"))
        assertTrue(com.example.data.LocalBillingRepository.isPromoCodeValid("  FREE10 "))
        assertTrue(!com.example.data.LocalBillingRepository.isPromoCodeValid("free20"))
        assertTrue(!com.example.data.LocalBillingRepository.isPromoCodeValid(""))
    }

    @Test
    fun proToolbarHas29Tools_andTransparentSmartDefaults() {
        assertEquals(29, com.example.model.ToolbarItemId.entries.size)
        val defaults = com.example.model.PersonalizationSettings()
        assertEquals(0.78f, defaults.toolbarOpacity, 0.001f)
        assertTrue(defaults.smartAutoFadeToolbar)
        assertEquals(false, defaults.shrinkToolbarToTwoTools)
        assertEquals(false, defaults.clearOnSwitchToHand)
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
        assertEquals(false, vm.uiState.value.autoCorrectPenEnabled)
        vm.toggleAutoCorrectPen()
        assertTrue(vm.uiState.value.autoCorrectPenEnabled)
        vm.setHandwritingLanguageTag("hi")
        assertEquals("hi", vm.uiState.value.handwritingLanguageTag)
    }

    @Test
    fun stylusPointMenu_defaultsAndActionCatalogAreComplete() {
        val defaults = com.example.model.PersonalizationSettings()
        assertTrue(defaults.penShortcutRingEnabled)
        assertEquals(8, defaults.stylusQuickMenuActions.size)
        assertTrue(com.example.model.StylusQuickMenuAction.TOGGLE_FULLSCREEN in defaults.stylusQuickMenuActions)
        assertTrue(com.example.model.StylusQuickMenuAction.PEN in defaults.stylusQuickMenuActions)
        assertTrue(com.example.model.StylusQuickMenuAction.ERASER in defaults.stylusQuickMenuActions)
        assertEquals(18, com.example.model.StylusQuickMenuAction.entries.size)
        assertEquals(6, defaults.stylusQuickMenuColors.size)
    }

    @Test
    fun homeWorkspaceModules_allSixEnabledByDefault() {
        val defaults = com.example.model.PersonalizationSettings()
        assertEquals(6, com.example.model.HomeWorkspaceModule.entries.size)
        assertEquals(
            com.example.model.HomeWorkspaceModule.entries.toList(),
            defaults.enabledHomeModules
        )
    }

    @Test
    fun overlayPaperColors_andCaptureVaultTypesAreConfigured() {
        val defaults = com.example.model.PersonalizationSettings()
        assertEquals(0xFFFAF8F2.toInt(), defaults.overlayPaperColorArgb)
        assertEquals(0.92f, defaults.overlayPaperAlpha, 0.001f)
        assertTrue(com.example.model.overlayPaperColorOptions.size >= 9)
        assertEquals(
            listOf(com.example.model.CaptureKind.SCREEN, com.example.model.CaptureKind.PAPER),
            com.example.model.CaptureKind.entries.toList()
        )
        assertTrue(com.example.model.AppDestination.CAPTURE_VAULT in com.example.model.AppDestination.entries)
    }

    @Test
    fun floatingButtonStyles_andUnlimitedToolCustomization_areConfigured() {
        val defaults = com.example.model.PersonalizationSettings()
        assertEquals(6, com.example.model.FloatingButtonStyle.entries.size)
        assertEquals(com.example.model.FloatingButtonStyle.SPLIT_CAPSULE, defaults.floatingButtonStyle)
        assertEquals(54, defaults.floatingButtonSizeDp)
        assertEquals(0.90f, defaults.floatingButtonOpacity, 0.001f)
        assertEquals(0xFF6D5BD0.toInt(), defaults.floatingButtonAccentArgb)
        assertTrue(defaults.floatingButtonShowLabel)
        assertTrue(defaults.floatingButtonEdgeSnap)
        assertTrue(defaults.floatingButtonDoubleTapToggle)
        assertEquals(5, com.example.model.PenStyle.entries.size)
        assertTrue(com.example.model.PenStyle.PENCIL in com.example.model.PenStyle.entries)
    }

    @Test
    fun workspaceProfiles_strokeDynamics_andRecordingModel_areConfigured() {
        val defaults = com.example.model.PersonalizationSettings()
        assertEquals(com.example.model.WorkspaceProfile.FULL_STUDIO, defaults.workspaceProfile)
        assertEquals(4, com.example.model.WorkspaceProfile.entries.size)
        assertEquals(0.45f, defaults.strokeStabilizerAmount, 0.001f)
        assertEquals(1.0f, defaults.pressureCurveIntensity, 0.001f)

        val rec = com.example.model.RecordedLessonItem(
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
    fun aiStudyPromptBuilder_andCloudModelFallback_workSafely() {
        val mathPrompt = com.example.data.AiStudyPromptBuilder.buildInstructionText(
            com.example.data.AiStudyMode.MATH_SOLVER,
            "2x + 6 = 14",
            hasImage = true
        )
        assertTrue(mathPrompt.contains("2x + 6 = 14"))
        assertTrue(mathPrompt.contains("image", ignoreCase = true))

        val unknownNote = com.example.data.CloudAiStudyNote(mode = "LEGACY_UNKNOWN")
        assertEquals(com.example.data.AiStudyMode.MATH_SOLVER, unknownNote.resolvedMode())
    }

    @Test
    fun appUpdateMatcher_normalizesGitHubAndJsonUrls() {
        assertEquals(
            "https://api.github.com/repos/alice/ScreenInk/releases/latest",
            com.example.data.AppUpdateVersionMatcher.normalizeSourceToEndpoint("alice/ScreenInk")
        )
        assertEquals(
            "https://api.github.com/repos/alice/ScreenInk/releases/latest",
            com.example.data.AppUpdateVersionMatcher.normalizeSourceToEndpoint("https://github.com/alice/ScreenInk")
        )
        assertEquals(
            "https://example.com/updates/version.json",
            com.example.data.AppUpdateVersionMatcher.normalizeSourceToEndpoint("https://example.com/updates/version.json")
        )
        val httpError = runCatching {
            com.example.data.AppUpdateVersionMatcher.normalizeSourceToEndpoint("http://example.com/version.json")
        }
        assertTrue(httpError.isFailure)
    }

    @Test
    fun appUpdateMatcher_parsesVersionJsonAndGitHubReleases() {
        val newerJson = """
            {
              "versionCode": 2,
              "versionName": "1.1",
              "apkUrl": "https://github.com/alice/ScreenInk/releases/download/v1.1/ScreenInk-1.1.apk",
              "changelog": "Added self-updater"
            }
        """.trimIndent()
        val res1 = com.example.data.AppUpdateVersionMatcher.parseVersionJson(newerJson, 1, "1.0")
        assertTrue(res1 is com.example.data.UpdateCheckResult.UpdateAvailable)
        val rel1 = (res1 as com.example.data.UpdateCheckResult.UpdateAvailable).release
        assertEquals(2, rel1.versionCode)
        assertEquals("1.1", rel1.versionName)

        val sameJson = """{"versionCode": 1, "versionName": "1.0", "apkUrl": "https://example.com/a.apk"}"""
        val res2 = com.example.data.AppUpdateVersionMatcher.parseVersionJson(sameJson, 1, "1.0")
        assertTrue(res2 is com.example.data.UpdateCheckResult.UpToDate)

        val ghRelease = """
            {
              "tag_name": "v1.10+build5",
              "name": "ScreenInk 1.10",
              "body": "Faster canvas",
              "html_url": "https://github.com/alice/ScreenInk/releases/tag/v1.10+build5",
              "assets": [
                {
                  "name": "ScreenInk-1.10.apk",
                  "browser_download_url": "https://github.com/alice/ScreenInk/releases/download/v1.10/ScreenInk-1.10.apk"
                }
              ]
            }
        """.trimIndent()
        val ghRes = com.example.data.AppUpdateVersionMatcher.parseGitHubReleaseJson(ghRelease, 1, "1.2")
        assertTrue(ghRes is com.example.data.UpdateCheckResult.UpdateAvailable)
        val ghRel = (ghRes as com.example.data.UpdateCheckResult.UpdateAvailable).release
        assertEquals(5, ghRel.versionCode)
        assertEquals("1.10", ghRel.versionName)
        assertTrue(com.example.data.AppUpdateVersionMatcher.isNewerVersion(-1, "1.10", 1, "1.2"))
        assertTrue(!com.example.data.AppUpdateVersionMatcher.isNewerVersion(-1, "1.0", 1, "1.0"))
    }
}


