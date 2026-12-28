package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.update.AppUpdateRepository
import com.example.update.InstalledAppVersion
import com.example.update.UpdateCheckOutcome
import com.example.update.UpdateDownloadOutcome
import com.example.update.UpdateSettingsSource
import com.example.update.UpdateUiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class AppUpdateViewModel(
    private val repository: AppUpdateRepository,
    private val settingsStore: UpdateSettingsSource,
    installedVersion: InstalledAppVersion,
    private val canRequestPackageInstalls: () -> Boolean,
    connectivityFlow: Flow<Boolean> = emptyFlow(),
    private val isNetworkConnected: () -> Boolean = { true },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val enableSelfUpdate: Boolean = true
) : ViewModel() {

    private val _uiState = MutableStateFlow(UpdateUiState(installedVersion = installedVersion))
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private val _installEvents = Channel<File>(Channel.BUFFERED)
    val installEvents: Flow<File> = _installEvents.receiveAsFlow()

    private var hasAttemptedAutoCheck = false
    private var hasCompletedAutoCheck = false
    private var hasDownloadFailedThisSession = false
    private var isAutoCheckInFlight = false
    private var autoCheckJob: Job? = null
    private var downloadJob: Job? = null

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            connectivityFlow.collect { connected ->
                if (enableSelfUpdate && connected && hasAttemptedAutoCheck && !hasCompletedAutoCheck) {
                    checkOnLaunchIfNeeded()
                }
            }
        }
    }

    fun checkOnLaunchIfNeeded() {
        if (!enableSelfUpdate) return
        hasAttemptedAutoCheck = true
        if (hasCompletedAutoCheck || hasDownloadFailedThisSession || isAutoCheckInFlight || _uiState.value.isChecking) return

        if (!isNetworkConnected()) {
            _uiState.update { state ->
                if (state.lastStatusMessage == null) {
                    state.copy(lastStatusMessage = "Waiting for internet connection to check for updates.")
                } else {
                    state
                }
            }
            return
        }

        isAutoCheckInFlight = true
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val myJob = coroutineContext[Job]
            try {
                val settings = settingsStore.getSettings()
                _uiState.update { it.copy(settings = settings) }
                if (settings.githubRepo.isBlank() && settings.customManifestUrl.isBlank()) {
                    hasCompletedAutoCheck = true
                    return@launch
                }
                when (val outcome = repository.checkForUpdate(settings)) {
                    is UpdateCheckOutcome.UpdateAvailable -> {
                        hasCompletedAutoCheck = true
                        _uiState.update {
                            it.copy(
                                availableManifest = outcome.manifest,
                                showUpdateDialog = !hasDownloadFailedThisSession && !it.isDownloading && !it.isVerifying,
                                lastStatusMessage = "Update v${outcome.manifest.versionName} is available."
                            )
                        }
                    }
                    is UpdateCheckOutcome.UpToDate -> {
                        hasCompletedAutoCheck = true
                        _uiState.update {
                            it.copy(
                                availableManifest = null,
                                showUpdateDialog = false,
                                lastStatusMessage = "Up to date (v${outcome.installed.versionName})."
                            )
                        }
                    }
                    is UpdateCheckOutcome.NotConfigured -> {
                        hasCompletedAutoCheck = true
                    }
                    is UpdateCheckOutcome.Error -> {
                        // Keep eligible for automatic retry when connectivity returns; never show an error popup on launch.
                        _uiState.update {
                            it.copy(lastStatusMessage = outcome.message)
                        }
                    }
                }
            } finally {
                if (autoCheckJob === myJob) {
                    isAutoCheckInFlight = false
                    autoCheckJob = null
                }
            }
        }
        autoCheckJob = job
        job.start()
    }

    fun checkManually() {
        if (!enableSelfUpdate) return
        if (_uiState.value.isChecking || _uiState.value.isDownloading) return

        autoCheckJob?.cancel()
        autoCheckJob = null
        isAutoCheckInFlight = false

        viewModelScope.launch {
            val settings = settingsStore.getSettings()
            _uiState.update {
                it.copy(
                    settings = settings,
                    isChecking = true,
                    errorMessage = null,
                    canRetryDownload = false,
                    lastStatusMessage = "Checking GitHub Releases..."
                )
            }

            when (val outcome = repository.checkForUpdate(settings)) {
                is UpdateCheckOutcome.UpdateAvailable -> {
                    hasCompletedAutoCheck = true
                    hasDownloadFailedThisSession = false
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            availableManifest = outcome.manifest,
                            showUpdateDialog = true,
                            lastStatusMessage = "Update v${outcome.manifest.versionName} available!"
                        )
                    }
                }
                is UpdateCheckOutcome.UpToDate -> {
                    hasCompletedAutoCheck = true
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            availableManifest = null,
                            showUpdateDialog = false,
                            lastStatusMessage = "You are on the latest version (v${outcome.installed.versionName})."
                        )
                    }
                }
                is UpdateCheckOutcome.NotConfigured -> {
                    hasCompletedAutoCheck = true
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            lastStatusMessage = outcome.message
                        )
                    }
                }
                is UpdateCheckOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            lastStatusMessage = outcome.message
                        )
                    }
                }
            }
        }
    }

    fun saveUpdateSettings(githubRepo: String, customManifestUrl: String) {
        viewModelScope.launch {
            settingsStore.saveSettings(githubRepo, customManifestUrl)
                .onSuccess { saved ->
                    _uiState.update {
                        it.copy(
                            settings = saved,
                            lastStatusMessage = if (saved.githubRepo.isBlank() && saved.customManifestUrl.isBlank()) {
                                "Update source cleared."
                            } else {
                                "Update source saved."
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(lastStatusMessage = err.message ?: "Invalid GitHub update settings.")
                    }
                }
        }
    }

    fun reopenAvailableUpdateDialog() {
        if (_uiState.value.availableManifest != null) {
            _uiState.update { it.copy(showUpdateDialog = true) }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun retryUpdateDownload() {
        _uiState.update { it.copy(errorMessage = null, canRetryDownload = false) }
        startUpdateDownload()
    }

    fun startUpdateDownload() {
        val manifest = _uiState.value.availableManifest ?: return
        if (_uiState.value.isDownloading || _uiState.value.isVerifying) return

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    showUpdateDialog = false,
                    isDownloading = true,
                    isVerifying = false,
                    downloadedBytes = 0L,
                    totalBytes = -1L,
                    downloadProgress = null,
                    errorMessage = null,
                    canRetryDownload = false
                )
            }

            val outcome = repository.downloadAndVerifyUpdate(
                manifest = manifest,
                onProgress = { downloaded, total ->
                    val progress = if (total > 0L) {
                        (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    } else {
                        null
                    }
                    _uiState.update {
                        it.copy(
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            downloadProgress = progress
                        )
                    }
                },
                onVerifying = {
                    _uiState.update {
                        it.copy(isVerifying = true)
                    }
                }
            )

            when (outcome) {
                is UpdateDownloadOutcome.Verified -> {
                    hasDownloadFailedThisSession = false
                    _uiState.update {
                        it.copy(
                            isDownloading = false,
                            isVerifying = false,
                            showUpdateDialog = false,
                            canRetryDownload = false,
                            verifiedApkPath = outcome.apkFile.absolutePath,
                            lastStatusMessage = "Verified APK v${outcome.manifest.versionName} ready to install."
                        )
                    }
                    requestInstallOrPermission(outcome.apkFile)
                }
                is UpdateDownloadOutcome.Cancelled -> {
                    _uiState.update {
                        it.copy(
                            isDownloading = false,
                            isVerifying = false,
                            showUpdateDialog = false,
                            downloadedBytes = 0L,
                            totalBytes = -1L,
                            downloadProgress = null,
                            canRetryDownload = false,
                            lastStatusMessage = "Update download cancelled."
                        )
                    }
                }
                is UpdateDownloadOutcome.Error -> {
                    hasDownloadFailedThisSession = true
                    _uiState.update {
                        it.copy(
                            isDownloading = false,
                            isVerifying = false,
                            showUpdateDialog = false,
                            downloadedBytes = 0L,
                            totalBytes = -1L,
                            downloadProgress = null,
                            errorMessage = outcome.message,
                            canRetryDownload = true,
                            lastStatusMessage = outcome.message
                        )
                    }
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        viewModelScope.launch(ioDispatcher) {
            repository.cleanStaleApks()
        }
        _uiState.update {
            it.copy(
                isDownloading = false,
                isVerifying = false,
                showUpdateDialog = false,
                downloadedBytes = 0L,
                totalBytes = -1L,
                downloadProgress = null,
                canRetryDownload = false,
                lastStatusMessage = "Update download cancelled."
            )
        }
    }

    fun onPermissionSettingsReturned() {
        val path = _uiState.value.verifiedApkPath
        val file = path?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
        if (file != null && canRequestPackageInstalls()) {
            _uiState.update { it.copy(showPermissionExplanation = false) }
            _installEvents.trySend(file)
        } else {
            _uiState.update {
                it.copy(
                    showPermissionExplanation = false,
                    lastStatusMessage = "Install permission not granted. You can retry later from Settings."
                )
            }
        }
    }

    fun dismissPermissionExplanation() {
        _uiState.update {
            it.copy(
                showPermissionExplanation = false,
                lastStatusMessage = "Installation postponed. You can continue playing v${it.installedVersion.versionName}."
            )
        }
    }

    fun onInstallerReturned() {
        _uiState.update {
            it.copy(
                showUpdateDialog = false,
                lastStatusMessage = "Installation cancelled or incomplete. You can continue playing v${it.installedVersion.versionName}."
            )
        }
    }

    fun onInstallerLaunchFailed(message: String) {
        hasDownloadFailedThisSession = true
        _uiState.update {
            it.copy(
                showUpdateDialog = false,
                errorMessage = message,
                canRetryDownload = it.availableManifest != null,
                lastStatusMessage = message
            )
        }
    }

    fun clearErrorMessage() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                canRetryDownload = false,
                showUpdateDialog = false
            )
        }
    }

    private fun requestInstallOrPermission(apkFile: File) {
        if (canRequestPackageInstalls()) {
            _installEvents.trySend(apkFile)
        } else {
            _uiState.update { it.copy(showPermissionExplanation = true) }
        }
    }
}
