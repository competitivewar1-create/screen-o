package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiCoachUiState
import com.example.ai.SscGeminiCoachService
import com.example.data.LocalStudySuiteRepository
import com.example.data.StudySuiteRepository
import com.example.data.local.PanDrawDatabase
import com.example.model.HtmlBookmarkItem
import com.example.model.HtmlDocumentSummary
import com.example.model.HtmlReaderTheme
import com.example.util.HtmlStarterTemplate
import com.example.util.HtmlUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HtmlViewerUiState(
    val documentId: Long? = null,
    val title: String = "HTML Studio",
    val filePath: String = "",
    val htmlContent: String = "",
    val lastScrollY: Int = 0,
    val scrollPercent: Float = 0f,
    val savedLocalStorageJson: String = "{}",
    val savedDomStateJson: String = "{}",
    val bookmarks: List<HtmlBookmarkItem> = emptyList(),
    val notesText: String = "",
    val readerTheme: HtmlReaderTheme = HtmlReaderTheme.DAY,
    val zoomPercent: Int = 100,
    val interactionCount: Int = 0,
    val reloadGeneration: Int = 0,
    val isLoading: Boolean = false,
    val isImporting: Boolean = false,
    val lastSavedAt: Long? = null,
)

class HtmlStudioViewModel(
    private val repository: StudySuiteRepository? = null,
    private val appContext: Context? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HtmlViewerUiState())
    val uiState: StateFlow<HtmlViewerUiState> = _uiState.asStateFlow()

    private val _aiState = MutableStateFlow<AiCoachUiState>(AiCoachUiState.Idle)
    val aiState: StateFlow<AiCoachUiState> = _aiState.asStateFlow()

    private val aiCoachService by lazy { SscGeminiCoachService(appContext) }

    val htmlDocuments: StateFlow<List<HtmlDocumentSummary>> =
        repository?.htmlDocuments?.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        ) ?: MutableStateFlow(emptyList())

    private var debouncedSaveJob: Job? = null
    private var aiJob: Job? = null

    init {
        if (repository != null) {
            viewModelScope.launch {
                runCatching { repository.syncBundledHtmlWorkspace() }
            }
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val db = PanDrawDatabase.getInstance(appContext)
                    val repo = LocalStudySuiteRepository(
                        context = appContext,
                        notebookDao = db.notebookDao(),
                        pdfDao = db.pdfDocumentDao(),
                        studyDao = db.studySessionDao(),
                        drawingDao = db.savedDrawingDao(),
                        htmlDao = db.htmlDocumentDao()
                    )
                    return HtmlStudioViewModel(repo, appContext) as T
                }
            }
    }

    fun importHtml(uri: Uri, onResult: (Long?) -> Unit) {
        val repo = repository ?: return onResult(null)
        _uiState.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            val entity = repo.importHtml(uri)
            _uiState.update { it.copy(isImporting = false) }
            if (entity != null) {
                openHtml(entity.id) { ok ->
                    onResult(if (ok) entity.id else null)
                }
            } else {
                onResult(null)
            }
        }
    }

    fun createFromTemplate(title: String, template: HtmlStarterTemplate, onResult: (Long?) -> Unit) {
        val html = HtmlUtils.buildTemplateHtml(template, title)
        createFromRawHtml(title.ifBlank { template.title }, html, onResult)
    }

    fun createFromRawHtml(title: String, rawHtml: String, onResult: (Long?) -> Unit) {
        val repo = repository ?: return onResult(null)
        _uiState.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            val entity = repo.createHtmlDocument(title, rawHtml)
            _uiState.update { it.copy(isImporting = false) }
            if (entity != null) {
                openHtml(entity.id) { ok ->
                    onResult(if (ok) entity.id else null)
                }
            } else {
                onResult(null)
            }
        }
    }

    fun openHtml(id: Long, onLoaded: (Boolean) -> Unit = {}) {
        val repo = repository ?: return onLoaded(false)
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val entity = repo.getHtmlDocument(id)
            if (entity == null) {
                _uiState.update { it.copy(isLoading = false) }
                onLoaded(false)
                return@launch
            }
            val content = HtmlUtils.readHtmlContent(entity.filePath)
            val theme = runCatching { HtmlReaderTheme.valueOf(entity.readerTheme) }
                .getOrDefault(HtmlReaderTheme.DAY)
            val bookmarks = HtmlUtils.decodeHtmlBookmarks(entity.bookmarksJson)

            _uiState.update { cur ->
                cur.copy(
                    documentId = entity.id,
                    title = entity.title,
                    filePath = entity.filePath,
                    htmlContent = content,
                    lastScrollY = entity.lastScrollY,
                    scrollPercent = entity.scrollPercent,
                    savedLocalStorageJson = entity.savedLocalStorageJson.ifBlank { "{}" },
                    savedDomStateJson = entity.savedDomStateJson.ifBlank { "{}" },
                    bookmarks = bookmarks,
                    notesText = entity.notesText,
                    readerTheme = theme,
                    zoomPercent = entity.zoomPercent.coerceIn(60, 220),
                    interactionCount = entity.interactionCount,
                    reloadGeneration = cur.reloadGeneration + 1,
                    isLoading = false,
                    lastSavedAt = entity.updatedAt
                )
            }
            onLoaded(true)
        }
    }

    fun updateProgressSnapshot(
        scrollY: Int,
        scrollPercent: Float,
        localStorageJson: String,
        domStateJson: String,
        interactionDelta: Int = 0,
        persistImmediately: Boolean = false,
    ) {
        _uiState.update { cur ->
            cur.copy(
                lastScrollY = scrollY.coerceAtLeast(0),
                scrollPercent = scrollPercent.coerceIn(0f, 100f),
                savedLocalStorageJson = localStorageJson.ifBlank { cur.savedLocalStorageJson },
                savedDomStateJson = domStateJson.ifBlank { cur.savedDomStateJson },
                interactionCount = cur.interactionCount + interactionDelta.coerceAtLeast(0)
            )
        }
        if (persistImmediately) {
            debouncedSaveJob?.cancel()
            persistCurrentHtml()
        } else {
            scheduleDebouncedPersist()
        }
    }

    fun addBookmark(label: String? = null) {
        val cur = _uiState.value
        val pct = cur.scrollPercent.toInt()
        val bm = HtmlBookmarkItem(
            id = "bm_${System.currentTimeMillis()}",
            label = label?.trim()?.takeIf { it.isNotBlank() } ?: "Spot • $pct%",
            scrollY = cur.lastScrollY,
            scrollPercent = cur.scrollPercent
        )
        _uiState.update { it.copy(bookmarks = listOf(bm) + it.bookmarks) }
        persistCurrentHtml()
    }

    fun removeBookmark(id: String) {
        _uiState.update { cur ->
            cur.copy(bookmarks = cur.bookmarks.filterNot { it.id == id })
        }
        persistCurrentHtml()
    }

    fun updateNotes(notes: String) {
        _uiState.update { it.copy(notesText = notes) }
        scheduleDebouncedPersist()
    }

    fun setReaderTheme(theme: HtmlReaderTheme) {
        _uiState.update { it.copy(readerTheme = theme) }
        persistCurrentHtml()
    }

    fun setZoomPercent(percent: Int) {
        _uiState.update { it.copy(zoomPercent = percent.coerceIn(60, 220)) }
        persistCurrentHtml()
    }

    fun triggerReload() {
        _uiState.update { it.copy(reloadGeneration = it.reloadGeneration + 1) }
    }

    fun resetProgress() {
        _uiState.update { cur ->
            cur.copy(
                lastScrollY = 0,
                scrollPercent = 0f,
                savedLocalStorageJson = "{}",
                savedDomStateJson = "{}",
                interactionCount = 0,
                reloadGeneration = cur.reloadGeneration + 1
            )
        }
        persistCurrentHtml()
    }

    fun saveEditedHtmlSource(newSource: String, onResult: (Boolean) -> Unit = {}) {
        val repo = repository ?: return onResult(false)
        val docId = _uiState.value.documentId ?: return onResult(false)
        viewModelScope.launch {
            val ok = repo.updateHtmlContent(docId, newSource)
            if (ok) {
                _uiState.update {
                    it.copy(
                        htmlContent = newSource,
                        reloadGeneration = it.reloadGeneration + 1
                    )
                }
                persistCurrentHtml()
            }
            onResult(ok)
        }
    }

    fun renameHtml(id: Long, title: String) {
        val repo = repository ?: return
        val clean = title.trim().ifBlank { return }
        viewModelScope.launch {
            repo.renameHtml(id, clean)
            if (_uiState.value.documentId == id) {
                _uiState.update { it.copy(title = clean) }
            }
        }
    }

    fun moveHtmlToFolder(id: Long, folderId: Long?) {
        val repo = repository ?: return
        viewModelScope.launch { repo.moveHtmlToFolder(id, folderId) }
    }

    fun toggleFavoriteHtml(id: Long) {
        val repo = repository ?: return
        viewModelScope.launch { repo.toggleFavoriteHtml(id) }
    }

    fun deleteHtml(id: Long) {
        val repo = repository ?: return
        viewModelScope.launch { repo.deleteHtml(id) }
    }

    private fun scheduleDebouncedPersist() {
        debouncedSaveJob?.cancel()
        debouncedSaveJob = viewModelScope.launch {
            delay(550L)
            persistCurrentHtmlInternal()
        }
    }

    fun persistCurrentHtml() {
        viewModelScope.launch {
            persistCurrentHtmlInternal()
        }
    }

    private suspend fun persistCurrentHtmlInternal() {
        val repo = repository ?: return
        val state = _uiState.value
        val docId = state.documentId ?: return
        repo.saveHtmlProgress(
            id = docId,
            scrollY = state.lastScrollY,
            scrollPercent = state.scrollPercent,
            localStorageJson = state.savedLocalStorageJson,
            domStateJson = state.savedDomStateJson,
            bookmarksJson = HtmlUtils.encodeHtmlBookmarks(state.bookmarks),
            notesText = state.notesText,
            readerTheme = state.readerTheme.name,
            zoomPercent = state.zoomPercent,
            interactionCount = state.interactionCount
        )
        _uiState.update { it.copy(lastSavedAt = System.currentTimeMillis()) }
    }

    fun clearAiState() {
        aiJob?.cancel()
        _aiState.value = AiCoachUiState.Idle
    }

    fun analyzeStudyProgress(
        statsJson: String,
        onSuccessJson: (String) -> Unit = {},
        onErrorMsg: (String) -> Unit = {},
    ) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiState.value = AiCoachUiState.Loading
            try {
                val report = aiCoachService.analyzeAttemptStats(statsJson)
                _aiState.value = AiCoachUiState.CoachReady(report)
                onSuccessJson(report.rawJson)
            } catch (e: TimeoutCancellationException) {
                Log.e("HtmlStudioVM", "Gemini coach analysis timed out", e)
                val msg = "AI analysis timed out. Please check your connection and try again."
                _aiState.value = AiCoachUiState.Error(msg)
                onErrorMsg(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("HtmlStudioVM", "Gemini coach analysis failed", e)
                val msg = e.localizedMessage ?: "Failed to analyze study progress."
                _aiState.value = AiCoachUiState.Error(msg)
                onErrorMsg(msg)
            }
        }
    }

    fun generateLineFactsAndQuiz(
        subjectName: String,
        chapterName: String,
        existingFacts: List<String> = emptyList(),
        weakSampleQuestions: List<String> = emptyList(),
        onSuccessJson: (String) -> Unit = {},
        onErrorMsg: (String) -> Unit = {},
    ) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiState.value = AiCoachUiState.Loading
            try {
                val pack = aiCoachService.generateChapterLineFactsAndQuiz(
                    subjectName = subjectName,
                    chapterName = chapterName,
                    existingFacts = existingFacts,
                    weakSampleQuestions = weakSampleQuestions
                )
                _aiState.value = AiCoachUiState.LineFactsReady(pack)
                onSuccessJson(pack.rawJson)
            } catch (e: TimeoutCancellationException) {
                Log.e("HtmlStudioVM", "Gemini chapter generation timed out", e)
                val msg = "AI chapter facts generation timed out. Please try again."
                _aiState.value = AiCoachUiState.Error(msg)
                onErrorMsg(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("HtmlStudioVM", "Gemini chapter generation failed", e)
                val msg = e.localizedMessage ?: "Failed to generate line-by-line facts."
                _aiState.value = AiCoachUiState.Error(msg)
                onErrorMsg(msg)
            }
        }
    }

    fun askStudyCoach(
        title: String,
        userPrompt: String,
        telemetryContext: String = "",
        onSuccessText: (String) -> Unit = {},
        onErrorMsg: (String) -> Unit = {},
    ) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiState.value = AiCoachUiState.Loading
            try {
                val answer = aiCoachService.streamStudyHelp(
                    userPrompt = userPrompt,
                    telemetryContext = telemetryContext,
                    onChunk = { partial ->
                        _aiState.value = AiCoachUiState.Streaming(partial)
                    }
                )
                _aiState.value = AiCoachUiState.TextReady(title = title, answerText = answer)
                onSuccessText(answer)
            } catch (e: TimeoutCancellationException) {
                Log.e("HtmlStudioVM", "Gemini study coach timed out", e)
                val msg = "AI coach timed out. Please try again."
                _aiState.value = AiCoachUiState.Error(msg)
                onErrorMsg(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("HtmlStudioVM", "Gemini study coach failed", e)
                val msg = e.localizedMessage ?: "AI Coach request failed."
                _aiState.value = AiCoachUiState.Error(msg)
                onErrorMsg(msg)
            }
        }
    }
}
