package com.example

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.DrawingSerializer
import com.example.data.GitHubUpdateChecker
import com.example.data.StudySuiteRepository
import com.example.data.local.HtmlDocumentEntity
import com.example.data.local.NotebookEntity
import com.example.data.local.PdfDocumentEntity
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.DrawingTool
import com.example.model.HtmlBookmarkItem
import com.example.model.HtmlDocumentSummary
import com.example.model.HtmlReaderTheme
import com.example.model.NotebookFolderSummary
import com.example.model.NotebookPageData
import com.example.model.NotebookSummary
import com.example.model.PdfBookmarkItem
import com.example.model.PdfDocumentSummary
import com.example.model.PdfReadingMode
import com.example.model.PdfReadingTheme
import com.example.model.StudySessionRecord
import com.example.util.HtmlStarterTemplate
import com.example.util.HtmlUtils
import com.example.util.PdfExportResult
import com.example.viewmodel.HtmlStudioViewModel
import com.example.viewmodel.PdfStudioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkspaceUpgradesTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun githubUpdateChecker_cleansSlugAndParsesApkRelease() {
        assertEquals("owner/atelier-app", GitHubUpdateChecker.cleanRepoSlug("https://github.com/owner/atelier-app.git"))
        assertEquals("owner/atelier-app", GitHubUpdateChecker.cleanRepoSlug("  owner/atelier-app/  "))
        assertEquals("", GitHubUpdateChecker.cleanRepoSlug("not-a-valid-slug"))

        val releaseJson = JSONObject().apply {
            put("tag_name", "v1.2+build24")
            put("name", "Atelier v1.2 (build 24)")
            put("body", "PDF Reader & HTML Runner")
            put("html_url", "https://github.com/owner/atelier-app/releases/tag/v1.2+build24")
            put("published_at", "2026-12-12T06:00:00Z")
            put("assets", JSONArray().apply {
                put(JSONObject().apply {
                    put("name", "mapping.txt")
                    put("browser_download_url", "https://example.com/mapping.txt")
                })
                put(JSONObject().apply {
                    put("name", "atelier-debug.apk")
                    put("browser_download_url", "https://example.com/atelier-debug.apk")
                })
            })
        }

        val parsed = GitHubUpdateChecker.parseReleaseJson(releaseJson, "owner/atelier-app")
        assertNotNull(parsed)
        assertEquals("v1.2+build24", parsed!!.tagName)
        assertEquals(24, parsed.buildNumber)
        assertEquals("https://example.com/atelier-debug.apk", parsed.apkDownloadUrl)

        assertTrue(GitHubUpdateChecker.isRemoteNewer(parsed, installedBuildNumber = 20, installedVersionName = "1.2"))
        assertFalse(GitHubUpdateChecker.isRemoteNewer(parsed, installedBuildNumber = 24, installedVersionName = "1.2"))
        assertFalse(GitHubUpdateChecker.isRemoteNewer(parsed, installedBuildNumber = 10, installedVersionName = "1.3"))
        assertTrue(GitHubUpdateChecker.isRemoteNewer(parsed, installedBuildNumber = 99, installedVersionName = "1.1"))
    }

    @Test
    fun serializer_roundTripsPdfBookmarksSorted() {
        val bookmarks = listOf(
            PdfBookmarkItem(pageIndex = 5, label = "Chapter 2", createdAt = 200L),
            PdfBookmarkItem(pageIndex = 1, label = "Syllabus", createdAt = 100L),
        )
        val encoded = DrawingSerializer.encodePdfBookmarks(bookmarks)
        val decoded = DrawingSerializer.decodePdfBookmarks(encoded)

        assertEquals(2, decoded.size)
        assertEquals(1, decoded[0].pageIndex)
        assertEquals("Syllabus", decoded[0].label)
        assertEquals(5, decoded[1].pageIndex)
        assertEquals("Chapter 2", decoded[1].label)
    }

    @Test
    fun htmlUtils_bookmarksAndTemplatesWorkCorrectly() {
        val bookmarks = listOf(
            HtmlBookmarkItem(id = "b1", label = "Quiz Start", scrollY = 420, scrollPercent = 35.5f, createdAt = 500L),
            HtmlBookmarkItem(id = "b2", label = "Summary", scrollY = 1100, scrollPercent = 92f, createdAt = 600L)
        )
        val json = HtmlUtils.encodeHtmlBookmarks(bookmarks)
        val restored = HtmlUtils.decodeHtmlBookmarks(json)

        assertEquals(2, restored.size)
        assertEquals("Quiz Start", restored[0].label)
        assertEquals(420, restored[0].scrollY)
        assertEquals(35.5f, restored[0].scrollPercent, 0.01f)

        val html = HtmlUtils.buildTemplateHtml(HtmlStarterTemplate.STUDY_TRACKER, "Physics <Unit 1>")
        assertTrue(html.contains("<title>Physics &lt;Unit 1&gt;</title>"))
        assertTrue(html.contains("localStorage"))
    }

    @Test
    fun pdfStudioViewModel_readerModesThemesBookmarksAndAnnotate() {
        val repo = InMemoryUpgradeRepository()
        val vm = PdfStudioViewModel(repo)

        assertEquals(PdfReadingMode.CONTINUOUS, vm.uiState.value.readingMode)
        assertEquals(PdfReadingTheme.DAY, vm.uiState.value.readingTheme)
        assertFalse(vm.uiState.value.isAnnotateMode)

        vm.cycleReadingTheme()
        assertEquals(PdfReadingTheme.SEPIA, vm.uiState.value.readingTheme)
        vm.cycleReadingTheme()
        assertEquals(PdfReadingTheme.NIGHT, vm.uiState.value.readingTheme)
        vm.cycleReadingTheme()
        assertEquals(PdfReadingTheme.DAY, vm.uiState.value.readingTheme)

        vm.toggleBookmarkForCurrentPage("Cover Page")
        assertTrue(vm.uiState.value.isCurrentPageBookmarked)
        assertEquals("Cover Page", vm.uiState.value.bookmarks.single().label)

        vm.toggleBookmarkForCurrentPage()
        assertFalse(vm.uiState.value.isCurrentPageBookmarked)

        vm.selectTool(DrawingTool.PAN)
        vm.toggleAnnotateMode(true)
        assertTrue(vm.uiState.value.isAnnotateMode)
        assertEquals(PdfReadingMode.SINGLE_PAGE, vm.uiState.value.readingMode)
        assertEquals(DrawingTool.PEN, vm.uiState.value.activeTool)

        vm.setReadingMode(PdfReadingMode.CONTINUOUS)
        assertFalse(vm.uiState.value.isAnnotateMode)
    }

    @Test
    fun htmlStudioViewModel_persistsProgressBookmarksNotesAndResets() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = InMemoryUpgradeRepository(context.cacheDir)
        val vm = HtmlStudioViewModel(repo)

        var createdId: Long? = null
        vm.createFromTemplate("My Tracker", HtmlStarterTemplate.STUDY_TRACKER) { id ->
            createdId = id
        }
        val deadline = System.currentTimeMillis() + 3_000L
        while (createdId == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(15)
        }
        assertNotNull(createdId)
        assertEquals("My Tracker", vm.uiState.value.title)
        assertTrue(vm.uiState.value.htmlContent.contains("My Tracker"))

        vm.updateProgressSnapshot(
            scrollY = 380,
            scrollPercent = 48.2f,
            localStorageJson = "{\"atelier_tracker_tasks_v1\":\"[]\"}",
            domStateJson = "{\"#notes\":\"Review chapter 3\"}",
            interactionDelta = 2,
            persistImmediately = true
        )
        assertEquals(380, vm.uiState.value.lastScrollY)
        assertEquals(48.2f, vm.uiState.value.scrollPercent, 0.01f)
        assertEquals(2, vm.uiState.value.interactionCount)

        vm.addBookmark("Midpoint")
        assertEquals(1, vm.uiState.value.bookmarks.size)
        assertEquals("Midpoint", vm.uiState.value.bookmarks.first().label)

        vm.setReaderTheme(HtmlReaderTheme.NIGHT)
        vm.setZoomPercent(999)
        assertEquals(220, vm.uiState.value.zoomPercent)
        assertEquals(HtmlReaderTheme.NIGHT, vm.uiState.value.readerTheme)

        vm.updateNotes("Finish problem set")
        vm.persistCurrentHtml()

        val saved = repo.storedHtml[createdId!!]!!
        assertEquals(380, saved.lastScrollY)
        assertEquals(48.2f, saved.scrollPercent, 0.01f)
        assertEquals("Finish problem set", saved.notesText)
        assertEquals(HtmlReaderTheme.NIGHT.name, saved.readerTheme)
        assertEquals(220, saved.zoomPercent)
        assertEquals(2, saved.interactionCount)

        vm.resetProgress()
        assertEquals(0, vm.uiState.value.lastScrollY)
        assertEquals(0f, vm.uiState.value.scrollPercent, 0.01f)
        assertEquals("{}", vm.uiState.value.savedLocalStorageJson)
        assertEquals(0, vm.uiState.value.interactionCount)
    }

    @Test
    fun htmlUtils_exportAndReplaceFromUri_workCorrectly() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertEquals("SSC_Quiz_2026.html", HtmlUtils.sanitizeHtmlFileName("SSC Quiz / 2026?.html"))
        assertEquals("atelier_page.html", HtmlUtils.sanitizeHtmlFileName("   "))

        val repo = InMemoryUpgradeRepository(context.cacheDir)
        val vm = HtmlStudioViewModel(repo, context)
        var createdId: Long? = null
        vm.createFromRawHtml("Export Test", "<html><body><h1>Initial</h1></body></html>") { id ->
            createdId = id
        }
        val deadline1 = System.currentTimeMillis() + 3_000L
        while (createdId == null && System.currentTimeMillis() < deadline1) {
            Thread.sleep(15)
        }
        assertNotNull(createdId)

        val outFile = File(context.cacheDir, "exported_test.html").apply { delete() }
        val outUri = android.net.Uri.fromFile(outFile)
        var exportOk: Boolean? = null
        vm.exportCurrentHtmlToUri(context, outUri) { ok -> exportOk = ok }
        val deadline2 = System.currentTimeMillis() + 3_000L
        while (exportOk == null && System.currentTimeMillis() < deadline2) {
            Thread.sleep(15)
        }
        assertEquals(true, exportOk)
        assertTrue(outFile.exists())
        assertTrue(outFile.readText().contains("<h1>Initial</h1>"))

        val inFile = File(context.cacheDir, "replacement_import.html").apply {
            writeText("<html><body><h2>Replaced Content</h2></body></html>", Charsets.UTF_8)
        }
        val inUri = android.net.Uri.fromFile(inFile)
        var replaceOk: Boolean? = null
        vm.replaceCurrentHtmlFromUri(context, inUri) { ok, _ -> replaceOk = ok }
        val deadline3 = System.currentTimeMillis() + 3_000L
        while (replaceOk == null && System.currentTimeMillis() < deadline3) {
            Thread.sleep(15)
        }
        assertEquals(true, replaceOk)
        assertTrue(vm.uiState.value.htmlContent.contains("<h2>Replaced Content</h2>"))
        assertEquals(1, vm.uiState.value.undoEditCount)

        outFile.delete()
        inFile.delete()
    }
}

private class InMemoryUpgradeRepository(
    private val tempDir: File? = null,
) : StudySuiteRepository {
    val storedHtml = mutableMapOf<Long, HtmlDocumentEntity>()
    private val htmlFlow = MutableStateFlow<List<HtmlDocumentEntity>>(emptyList())
    private var nextHtmlId = 1L

    override val folders: Flow<List<NotebookFolderSummary>> = MutableStateFlow(emptyList())
    override val notebooks: Flow<List<NotebookSummary>> = MutableStateFlow(emptyList())
    override suspend fun createFolder(name: String, colorArgb: Int): Long = 1L
    override suspend fun deleteFolder(folderId: Long) {}
    override suspend fun moveNotebookToFolder(notebookId: Long, folderId: Long?) {}
    override suspend fun getNotebook(id: Long): NotebookEntity? = null
    override suspend fun createNotebook(
        title: String,
        subject: String,
        coverColorArgb: Int,
        defaultStyle: CanvasStyle,
        folderId: Long?,
    ): Long = 1L
    override suspend fun renameNotebook(id: Long, title: String, subject: String, coverColorArgb: Int) {}
    override suspend fun deleteNotebook(id: Long) {}
    override suspend fun getPagesForNotebook(notebookId: Long): List<NotebookPageData> = emptyList()
    override suspend fun addPageToNotebook(notebookId: Long, canvasStyle: CanvasStyle): NotebookPageData =
        NotebookPageData(1L, notebookId, 0, canvasStyle, "", 0L)
    override suspend fun deletePageFromNotebook(notebookId: Long, pageId: Long) {}
    override suspend fun saveNotebookPage(page: NotebookPageData) {}
    override suspend fun exportNotebookAsPdf(title: String, pages: List<NotebookPageData>, saveToDownloads: Boolean): PdfExportResult? = null

    override val pdfDocuments: Flow<List<PdfDocumentSummary>> = MutableStateFlow(emptyList())
    override suspend fun importPdf(uri: Uri): PdfDocumentEntity? = null
    override suspend fun getPdfDocument(id: Long): PdfDocumentEntity? = null
    override suspend fun savePdfAnnotations(id: Long, lastOpenedPage: Int, annotationsByPage: Map<Int, List<DrawingElement>>) {}
    override suspend fun deletePdf(id: Long) {}
    override suspend fun exportAnnotatedPdf(title: String, sourceFilePath: String, annotationsByPage: Map<Int, List<DrawingElement>>, saveToDownloads: Boolean): PdfExportResult? = null

    override val htmlDocuments: Flow<List<HtmlDocumentSummary>> = htmlFlow.map { list ->
        list.map { e ->
            HtmlDocumentSummary(
                id = e.id,
                title = e.title,
                filePath = e.filePath,
                scrollPercent = e.scrollPercent,
                interactionCount = e.interactionCount,
                hasSavedState = e.scrollPercent > 0.01f,
                folderId = e.folderId,
                isFavorite = e.isFavorite,
                updatedAt = e.updatedAt
            )
        }
    }

    override suspend fun createHtmlDocument(title: String, htmlContent: String): HtmlDocumentEntity {
        val id = nextHtmlId++
        val path = tempDir?.let { dir ->
            File(dir, "test_html_$id.html").apply { writeText(htmlContent) }.absolutePath
        } ?: ""
        val entity = HtmlDocumentEntity(
            id = id,
            title = title,
            filePath = path,
            createdAt = 1000L,
            updatedAt = 1000L
        )
        storedHtml[id] = entity
        htmlFlow.update { storedHtml.values.toList() }
        return entity
    }

    override suspend fun getHtmlDocument(id: Long): HtmlDocumentEntity? = storedHtml[id]

    override suspend fun updateHtmlContent(id: Long, htmlContent: String): Boolean {
        val cur = storedHtml[id] ?: return false
        if (cur.filePath.isNotBlank()) {
            File(cur.filePath).writeText(htmlContent, Charsets.UTF_8)
        }
        storedHtml[id] = cur.copy(updatedAt = cur.updatedAt + 1L)
        htmlFlow.update { storedHtml.values.toList() }
        return true
    }

    override suspend fun saveHtmlProgress(
        id: Long,
        scrollY: Int,
        scrollPercent: Float,
        localStorageJson: String,
        domStateJson: String,
        bookmarksJson: String,
        notesText: String,
        readerTheme: String,
        zoomPercent: Int,
        interactionCount: Int,
    ) {
        val cur = storedHtml[id] ?: return
        storedHtml[id] = cur.copy(
            lastScrollY = scrollY,
            scrollPercent = scrollPercent,
            savedLocalStorageJson = localStorageJson,
            savedDomStateJson = domStateJson,
            bookmarksJson = bookmarksJson,
            notesText = notesText,
            readerTheme = readerTheme,
            zoomPercent = zoomPercent,
            interactionCount = interactionCount,
            updatedAt = 2000L
        )
        htmlFlow.update { storedHtml.values.toList() }
    }

    override val studySessions: Flow<List<StudySessionRecord>> = MutableStateFlow(emptyList())
    override suspend fun recordStudySession(label: String, durationMinutes: Int, completedAt: Long, dayKey: String) {}
}
