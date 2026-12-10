package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiStudyMode
import com.example.data.BackupImportOutcome
import com.example.data.CloudAiStudyNote
import com.example.data.CloudBackupRecord
import com.example.data.CloudSyncRepository
import com.example.data.CloudUserProfile
import com.example.data.local.PanDrawDatabase
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudStreamState<out T> {
    data object Loading : CloudStreamState<Nothing>
    data class Success<T>(val data: T) : CloudStreamState<T>
    data class Error(val message: String) : CloudStreamState<Nothing>
}

class CloudSyncViewModel(
    private val repository: CloudSyncRepository,
    private val localDb: PanDrawDatabase,
    private val currentUserId: String,
    private val displayName: String,
    private val email: String?,
) : ViewModel() {

    private companion object {
        const val TAG = "CloudSyncVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    val userProfile: StateFlow<CloudStreamState<CloudUserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<CloudUserProfile?, CloudStreamState<CloudUserProfile?>> { CloudStreamState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user profile", rootError)
                emit(CloudStreamState.Error(rootError.message ?: "Failed to load cloud profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = CloudStreamState.Loading
            )

    val cloudBackups: StateFlow<CloudStreamState<List<CloudBackupRecord>>> =
        repository.observeCloudBackups(currentUserId)
            .map<List<CloudBackupRecord>, CloudStreamState<List<CloudBackupRecord>>> { CloudStreamState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cloud backups", rootError)
                emit(CloudStreamState.Error(rootError.message ?: "Failed to load cloud backups"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = CloudStreamState.Loading
            )

    val aiStudyNotes: StateFlow<CloudStreamState<List<CloudAiStudyNote>>> =
        repository.observeAiStudyNotes(currentUserId)
            .map<List<CloudAiStudyNote>, CloudStreamState<List<CloudAiStudyNote>>> { CloudStreamState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing saved AI study notes", rootError)
                emit(CloudStreamState.Error(rootError.message ?: "Failed to load saved AI study notes"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = CloudStreamState.Loading
            )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                userId = currentUserId,
                displayName = displayName,
                email = email
            )
        }
    }

    fun syncWorkspaceToCloud(title: String, onComplete: (Result<String>) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.uploadWorkspaceBackup(
                userId = currentUserId,
                title = title,
                displayName = displayName,
                email = email,
                localDb = localDb
            )
            _isBusy.value = false
            onComplete(result)
        }
    }

    fun restoreFromCloud(backup: CloudBackupRecord, onComplete: (Result<BackupImportOutcome>) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.restoreCloudBackup(backup, localDb)
            _isBusy.value = false
            onComplete(result)
        }
    }

    fun deleteCloudBackup(backupId: String, onComplete: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteCloudBackup(currentUserId, backupId)
            _isBusy.value = false
            onComplete(result)
        }
    }

    fun saveAiStudyNote(
        mode: AiStudyMode,
        prompt: String,
        headline: String,
        body: String,
        onComplete: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveAiStudyNote(currentUserId, mode, prompt, headline, body)
            _isBusy.value = false
            onComplete(result)
        }
    }

    fun deleteAiStudyNote(noteId: String, onComplete: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteAiStudyNote(currentUserId, noteId)
            _isBusy.value = false
            onComplete(result)
        }
    }
}
