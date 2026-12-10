package com.example.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AppUpdateRelease
import com.example.data.AppUpdateRepository
import com.example.data.UpdateCheckResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data class Checking(val source: String) : AppUpdateUiState
    data class UpToDate(val latestVersionName: String?) : AppUpdateUiState
    data class UpdateAvailable(val release: AppUpdateRelease) : AppUpdateUiState
    data class Downloading(val release: AppUpdateRelease, val progress: Float) : AppUpdateUiState
    data class ReadyToInstall(
        val release: AppUpdateRelease,
        val apkFile: File,
        val needsInstallPermission: Boolean,
    ) : AppUpdateUiState
    data class Error(val message: String) : AppUpdateUiState
}

class AppUpdateViewModel(
    private val repository: AppUpdateRepository,
) : ViewModel() {

    private val _sourceInput = MutableStateFlow(repository.getSavedSource())
    val sourceInput: StateFlow<String> = _sourceInput.asStateFlow()

    private val _autoCheckEnabled = MutableStateFlow(repository.isAutoCheckEnabled())
    val autoCheckEnabled: StateFlow<Boolean> = _autoCheckEnabled.asStateFlow()

    private val _autoPromptPending = MutableStateFlow(false)
    val autoPromptPending: StateFlow<Boolean> = _autoPromptPending.asStateFlow()

    private val _uiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    val currentVersionName: String = BuildConfig.VERSION_NAME
    val currentVersionCode: Int = BuildConfig.VERSION_CODE

    private var activeJob: Job? = null
    private var autoCheckAttemptedThisSession = false

    fun updateSourceInput(value: String) {
        _sourceInput.value = value
    }

    fun resetToDefaultSource() {
        _sourceInput.value = AppUpdateRepository.DEFAULT_UPDATE_SOURCE
        repository.saveSource(AppUpdateRepository.DEFAULT_UPDATE_SOURCE)
    }

    fun setAutoCheckEnabled(enabled: Boolean) {
        _autoCheckEnabled.value = enabled
        repository.setAutoCheckEnabled(enabled)
    }

    fun consumeAutoPrompt() {
        _autoPromptPending.value = false
    }

    fun clearStatus() {
        activeJob?.cancel()
        _uiState.value = AppUpdateUiState.Idle
    }

    fun autoCheckOnLaunch() {
        if (autoCheckAttemptedThisSession || !_autoCheckEnabled.value) return
        if (_uiState.value !is AppUpdateUiState.Idle) return
        autoCheckAttemptedThisSession = true
        val raw = _sourceInput.value.trim().ifBlank { AppUpdateRepository.DEFAULT_UPDATE_SOURCE }
        activeJob = viewModelScope.launch {
            repository.checkForUpdates(raw).onSuccess { res ->
                if (res is UpdateCheckResult.UpdateAvailable &&
                    !repository.isReleaseSuppressedForAutoPrompt(res.release.apkDownloadUrl)
                ) {
                    _uiState.value = AppUpdateUiState.UpdateAvailable(res.release)
                    _autoPromptPending.value = true
                }
            }
            // Silent failure on background launch check so offline launches never show error popups.
        }
    }

    fun checkForUpdates() {
        val raw = _sourceInput.value.trim().ifBlank {
            AppUpdateRepository.DEFAULT_UPDATE_SOURCE.also { _sourceInput.value = it }
        }
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.value = AppUpdateUiState.Checking(raw)
            repository.checkForUpdates(raw)
                .onSuccess { res ->
                    _uiState.value = when (res) {
                        is UpdateCheckResult.UpToDate -> AppUpdateUiState.UpToDate(res.latestVersionName)
                        is UpdateCheckResult.UpdateAvailable -> AppUpdateUiState.UpdateAvailable(res.release)
                    }
                }
                .onFailure { err ->
                    _uiState.value = AppUpdateUiState.Error(
                        err.localizedMessage ?: "Failed to check for updates."
                    )
                }
        }
    }

    fun downloadAndPrepareInstall(release: AppUpdateRelease) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.value = AppUpdateUiState.Downloading(release, 0f)
            repository.downloadApk(
                apkUrl = release.apkDownloadUrl,
                versionName = release.versionName,
                onProgress = { pct ->
                    _uiState.value = AppUpdateUiState.Downloading(release, pct)
                }
            ).onSuccess { apkFile ->
                _uiState.value = AppUpdateUiState.ReadyToInstall(
                    release = release,
                    apkFile = apkFile,
                    needsInstallPermission = !repository.canInstallPackages()
                )
            }.onFailure { err ->
                _uiState.value = AppUpdateUiState.Error(
                    err.localizedMessage ?: "Failed to download APK update."
                )
            }
        }
    }

    fun markInstallLaunched(release: AppUpdateRelease) {
        repository.markApkInstallLaunched(release.apkDownloadUrl)
    }

    fun dismissAutoPrompt(release: AppUpdateRelease) {
        repository.dismissReleasePrompt(release.apkDownloadUrl)
    }

    fun refreshInstallPermission() {
        val current = _uiState.value
        if (current is AppUpdateUiState.ReadyToInstall) {
            _uiState.value = current.copy(
                needsInstallPermission = !repository.canInstallPackages()
            )
        }
    }

    fun buildInstallPermissionIntent(): Intent = repository.buildInstallPermissionIntent()

    fun buildInstallApkIntent(apkFile: File): Intent = repository.buildInstallApkIntent(apkFile)

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AppUpdateViewModel(AppUpdateRepository(appContext)) as T
                }
            }
        }
    }
}
