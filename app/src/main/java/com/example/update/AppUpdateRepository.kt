package com.example.update

import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException
import java.net.UnknownHostException

class AppUpdateRepository(
    private val transport: UpdateTransport,
    private val apkVerifier: ApkVerifier,
    private val updatesCacheDir: File,
    private val installedVersion: InstalledAppVersion
) {

    suspend fun checkForUpdate(settings: UpdateSettings): UpdateCheckOutcome {
        val customUrl = settings.customManifestUrl.trim()
        val repoSlug = TrustedGitHubUrlValidator.normalizeGitHubRepoSlug(settings.githubRepo)

        if (customUrl.isBlank() && repoSlug == null) {
            return UpdateCheckOutcome.NotConfigured(
                "Set your GitHub repository (owner/repo) in Settings to enable automatic APK updates."
            )
        }

        return try {
            val manifest = if (customUrl.isNotBlank()) {
                fetchManifestFromUrl(customUrl)
            } else {
                fetchManifestFromGitHubRepo(requireNotNull(repoSlug))
            }

            if (manifest == null) {
                UpdateCheckOutcome.UpToDate(installed = installedVersion)
            } else if (UpdateVersionComparator.isUpdateAvailable(manifest, installedVersion)) {
                UpdateCheckOutcome.UpdateAvailable(manifest)
            } else {
                UpdateCheckOutcome.UpToDate(
                    installed = installedVersion,
                    latestVersionName = manifest.versionName
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (se: SecurityUntrustedUrlException) {
            UpdateCheckOutcome.Error(se.message ?: "Blocked untrusted update source.")
        } catch (e: IOException) {
            val msg = if (e is UnknownHostException) {
                "No internet connection. Could not check GitHub for updates."
            } else {
                e.message?.takeIf { it.isNotBlank() } ?: "Unable to check GitHub for updates."
            }
            UpdateCheckOutcome.Error(msg)
        } catch (t: Throwable) {
            UpdateCheckOutcome.Error(t.message?.takeIf { it.isNotBlank() } ?: "Failed to check for updates.")
        }
    }

    suspend fun downloadAndVerifyUpdate(
        manifest: UpdateManifest,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        onVerifying: () -> Unit
    ): UpdateDownloadOutcome {
        if (!TrustedGitHubUrlValidator.isTrustedApkDownloadUrl(manifest.apkUrl)) {
            return UpdateDownloadOutcome.Error("Update download blocked: APK URL is not an official GitHub asset.")
        }

        val targetFile = File(updatesCacheDir, "natish-court-piece-update.apk")
        return try {
            cleanStaleApks(except = null)
            transport.downloadFile(manifest.apkUrl, targetFile, onProgress)

            onVerifying()
            when (val verification = apkVerifier.verifyApk(targetFile, manifest, installedVersion)) {
                is ApkVerificationResult.Valid -> UpdateDownloadOutcome.Verified(targetFile, manifest)
                is ApkVerificationResult.Invalid -> {
                    targetFile.delete()
                    UpdateDownloadOutcome.Error(verification.reason)
                }
            }
        } catch (ce: CancellationException) {
            targetFile.delete()
            UpdateDownloadOutcome.Cancelled
        } catch (se: SecurityUntrustedUrlException) {
            targetFile.delete()
            UpdateDownloadOutcome.Error(se.message ?: "Blocked untrusted APK download source.")
        } catch (e: IOException) {
            targetFile.delete()
            val msg = if (e is UnknownHostException) {
                "Connection lost while downloading the update. Please try again."
            } else {
                e.message?.takeIf { it.isNotBlank() } ?: "Download interrupted. Please try again."
            }
            UpdateDownloadOutcome.Error(msg)
        } catch (t: Throwable) {
            targetFile.delete()
            UpdateDownloadOutcome.Error(t.message?.takeIf { it.isNotBlank() } ?: "Failed to download APK update.")
        }
    }

    fun cleanStaleApks(except: File? = null) {
        if (!updatesCacheDir.exists()) return
        updatesCacheDir.listFiles()?.forEach { file ->
            if (except == null || file.absolutePath != except.absolutePath) {
                file.delete()
            }
        }
    }

    private suspend fun fetchManifestFromUrl(url: String): UpdateManifest {
        if (!TrustedGitHubUrlValidator.isTrustedGitHubUrl(url)) {
            throw SecurityUntrustedUrlException("Manifest URL must be an official HTTPS GitHub URL.")
        }
        val response = transport.getText(url)
        if (response.statusCode == 404) {
            throw IOException("Release manifest was not found on GitHub.")
        }
        if (response.statusCode !in 200..299) {
            throw IOException("GitHub returned HTTP ${response.statusCode} while checking updates.")
        }
        return UpdateManifestParser.parseManifestJson(response.body)
    }

    private suspend fun fetchManifestFromGitHubRepo(repoSlug: String): UpdateManifest? {
        // 1. Prefer version.json attached directly to the latest GitHub Release
        val releaseManifestUrl = "https://github.com/$repoSlug/releases/latest/download/version.json"
        val releaseManifestResp = transport.getText(releaseManifestUrl)
        if (releaseManifestResp.statusCode in 200..299 && releaseManifestResp.body.isNotBlank()) {
            return UpdateManifestParser.parseManifestJson(releaseManifestResp.body)
        }

        // 2. Query GitHub Releases API (supports both attached version.json and direct .apk release assets)
        val latestApiUrl = "https://api.github.com/repos/$repoSlug/releases/latest"
        val apiResp = transport.getText(latestApiUrl, acceptHeader = "application/vnd.github+json")
        if (apiResp.statusCode in 200..299 && apiResp.body.isNotBlank()) {
            val assetManifestUrl = UpdateManifestParser.extractManifestAssetUrlFromReleaseJson(apiResp.body)
            if (!assetManifestUrl.isNullOrBlank()) {
                return fetchManifestFromUrl(assetManifestUrl)
            }
            val parsedRelease = UpdateManifestParser.parseGitHubLatestReleaseJson(apiResp.body)
            if (parsedRelease != null) {
                return parsedRelease
            }
        }

        // 3. Fallback to version.json on main / master branch
        for (branch in listOf("main", "master")) {
            val rawUrl = "https://raw.githubusercontent.com/$repoSlug/$branch/version.json"
            val rawResp = transport.getText(rawUrl)
            if (rawResp.statusCode in 200..299 && rawResp.body.isNotBlank()) {
                return UpdateManifestParser.parseManifestJson(rawResp.body)
            }
        }

        if (apiResp.statusCode == 404) {
            throw IOException("No published GitHub releases or version.json manifest found for $repoSlug.")
        }
        if (apiResp.statusCode == 403) {
            throw IOException("GitHub rate limit reached. Please try checking again shortly.")
        }
        if (apiResp.statusCode !in 200..299) {
            throw IOException("Unable to reach GitHub releases (HTTP ${apiResp.statusCode}).")
        }
        return null
    }
}
