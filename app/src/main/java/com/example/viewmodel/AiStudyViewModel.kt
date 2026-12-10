package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiStreamChunk
import com.example.data.AiStudyMode
import com.example.data.AiStudyPromptBuilder
import com.example.data.FirebaseAiStudyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AiStudyUiState {
    data object Idle : AiStudyUiState
    data object Loading : AiStudyUiState
    data class Streaming(
        val mode: AiStudyMode,
        val headline: String,
        val text: String,
        val modelName: String,
    ) : AiStudyUiState

    data class Success(
        val mode: AiStudyMode,
        val prompt: String,
        val headline: String,
        val text: String,
        val modelName: String,
    ) : AiStudyUiState

    data class Error(val message: String) : AiStudyUiState
}

class AiStudyViewModel(
    private val repository: FirebaseAiStudyRepository = FirebaseAiStudyRepository(),
) : ViewModel() {

    private companion object {
        const val TAG = "AiStudyViewModel"
    }

    private val _uiState = MutableStateFlow<AiStudyUiState>(AiStudyUiState.Idle)
    val uiState: StateFlow<AiStudyUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null

    fun clearResult() {
        activeJob?.cancel()
        _uiState.value = AiStudyUiState.Idle
    }

    fun generateStudyHelp(
        mode: AiStudyMode,
        input: String,
        attachedImage: Bitmap? = null,
    ) {
        activeJob?.cancel()
        val headline = AiStudyPromptBuilder.buildHeadline(mode)
        activeJob = viewModelScope.launch {
            _uiState.value = AiStudyUiState.Loading
            try {
                repository.streamStudyHelp(mode, input, attachedImage).collect { chunk ->
                    when (chunk) {
                        is AiStreamChunk.Partial -> {
                            _uiState.value = AiStudyUiState.Streaming(
                                mode = mode,
                                headline = headline,
                                text = chunk.text,
                                modelName = chunk.modelName
                            )
                        }
                        is AiStreamChunk.Completed -> {
                            _uiState.value = AiStudyUiState.Success(
                                mode = mode,
                                prompt = input.trim().ifBlank { "[Image attachment]" },
                                headline = headline,
                                text = chunk.text,
                                modelName = chunk.modelName
                            )
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini study request timed out after failover", e)
                _uiState.value = AiStudyUiState.Error("Request timed out. Check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI study generation failed", e)
                _uiState.value = AiStudyUiState.Error(
                    e.localizedMessage ?: "Gemini request failed. Please try again."
                )
            }
        }
    }
}
