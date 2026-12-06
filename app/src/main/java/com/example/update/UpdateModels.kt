package com.example.update

import java.io.File

data class InstalledAppVersion(
    val packageName: String,
    val versionCode: Long,
    val versionName: String
)

data class UpdateManifest(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String,
    val sha256: String = ""
)

data class UpdateSettings(
    val githubRepo: String = "",
    val customManifestUrl: String = ""
)

sealed interface ApkVerificationResult {
    data object Valid : ApkVerificationResult
    data class Invalid(val reason: String) : ApkVerificationResult
}

sealed interface UpdateCheckOutcome {
    data class UpdateAvailable(val manifest: UpdateManifest) : UpdateCheckOutcome
    data class UpToDate(
        val installed: InstalledAppVersion,
        val latestVersionName: String? = null
    ) : UpdateCheckOutcome
    data class NotConfigured(val message: String) : UpdateCheckOutcome
    data class Error(val message: String) : UpdateCheckOutcome
}

sealed interface UpdateDownloadOutcome {
    data class Verified(
        val apkFile: File,
        val manifest: UpdateManifest
    ) : UpdateDownloadOutcome
    data object Cancelled : UpdateDownloadOutcome
    data class Error(val message: String) : UpdateDownloadOutcome
}

data class UpdateUiState(
    val installedVersion: InstalledAppVersion,
    val settings: UpdateSettings = UpdateSettings(),
    val isChecking: Boolean = false,
    val lastStatusMessage: String? = null,
    val availableManifest: UpdateManifest? = null,
    val showUpdateDialog: Boolean = false,
    val isDownloading: Boolean = false,
    val isVerifying: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val downloadProgress: Float? = null,
    val verifiedApkPath: String? = null,
    val showPermissionExplanation: Boolean = false,
    val errorMessage: String? = null,
    val canRetryDownload: Boolean = false
)
