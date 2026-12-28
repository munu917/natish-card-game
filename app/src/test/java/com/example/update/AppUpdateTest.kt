package com.example.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class AppUpdateTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val installed = InstalledAppVersion(
        packageName = "com.aistudio.courtpiece.krmvxq",
        versionCode = 1L,
        versionName = "1.0"
    )

    private class FakeUpdateTransport(
        private val textResponses: Map<String, HttpTextResponse> = emptyMap(),
        private val textException: Throwable? = null,
        private val downloadBehavior: (String, File, (Long, Long) -> Unit) -> Unit = { _, _, _ -> }
    ) : UpdateTransport {
        override suspend fun getText(url: String, acceptHeader: String): HttpTextResponse {
            textException?.let { throw it }
            return textResponses[url] ?: HttpTextResponse(statusCode = 404, body = "")
        }

        override suspend fun downloadFile(
            url: String,
            destinationFile: File,
            onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
        ) {
            downloadBehavior(url, destinationFile, onProgress)
        }
    }

    private class FakeApkVerifier(
        private val result: ApkVerificationResult
    ) : ApkVerifier {
        override fun verifyApk(
            apkFile: File,
            expectedManifest: UpdateManifest,
            installedVersion: InstalledAppVersion
        ): ApkVerificationResult = result
    }

    @Test
    fun trustedGitHubUrlValidatorAllowsOfficialHostsAndBlocksUntrustedSources() {
        assertEquals(
            "natish/court-piece",
            TrustedGitHubUrlValidator.normalizeGitHubRepoSlug("https://github.com/natish/court-piece.git")
        )
        assertEquals(
            "natish/court-piece",
            TrustedGitHubUrlValidator.normalizeGitHubRepoSlug("natish/court-piece/")
        )
        assertNull(TrustedGitHubUrlValidator.normalizeGitHubRepoSlug("https://evil.com/natish/court-piece"))
        assertNull(TrustedGitHubUrlValidator.normalizeGitHubRepoSlug("only-owner"))

        assertTrue(
            TrustedGitHubUrlValidator.isTrustedApkDownloadUrl(
                "https://github.com/natish/court-piece/releases/download/v1.1/app-debug.apk"
            )
        )
        assertTrue(
            TrustedGitHubUrlValidator.isTrustedApkDownloadUrl(
                "https://objects.githubusercontent.com/github-production-release-asset-12345"
            )
        )
        assertTrue(
            TrustedGitHubUrlValidator.isTrustedApkDownloadUrl(
                "https://release-assets.githubusercontent.com/github-production-release-asset-12345"
            )
        )
        assertTrue(
            TrustedGitHubUrlValidator.isTrustedApkDownloadUrl(
                "https://github-releases.githubusercontent.com/github-production-release-asset-12345"
            )
        )
        assertFalse(
            TrustedGitHubUrlValidator.isTrustedApkDownloadUrl(
                "http://github.com/natish/court-piece/releases/download/v1.1/app-debug.apk"
            )
        )
        assertFalse(
            TrustedGitHubUrlValidator.isTrustedApkDownloadUrl(
                "https://evil-mirror.example.com/app-debug.apk"
            )
        )
        assertFalse(
            TrustedGitHubUrlValidator.isTrustedApkDownloadUrl(
                "https://github.com@evil.com/releases/download/v1.1/app-debug.apk"
            )
        )
    }

    @Test
    fun manifestAndGitHubReleaseParsingHandlesValidDraftsAndMalformedInputs() {
        val manifest = UpdateManifestParser.parseManifestJson(
            """
            {
              "versionCode": 2,
              "versionName": "v1.1.0",
              "apkUrl": "https://github.com/natish/court/releases/download/v1.1.0/natish.apk",
              "releaseNotes": "Fixed Joker rules & added updates.",
              "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
            }
            """.trimIndent()
        )
        assertEquals(2L, manifest.versionCode)
        assertEquals("1.1.0", manifest.versionName)
        assertTrue(UpdateVersionComparator.isUpdateAvailable(manifest, installed))

        val releaseJson = """
            {
              "tag_name": "v1.2",
              "draft": false,
              "prerelease": false,
              "body": "versionCode: 3\nAdded Naresh Court observer mode.",
              "assets": [
                {
                  "name": "natish-v1.2.apk",
                  "browser_download_url": "https://github.com/natish/court/releases/download/v1.2/natish-v1.2.apk"
                }
              ]
            }
        """.trimIndent()
        val parsedRelease = UpdateManifestParser.parseGitHubLatestReleaseJson(releaseJson)
        assertNotNull(parsedRelease)
        assertEquals(3L, parsedRelease!!.versionCode)
        assertEquals("1.2", parsedRelease.versionName)

        val draftJson = """
            {
              "tag_name": "v9.9",
              "draft": true,
              "prerelease": false,
              "assets": [
                {
                  "name": "draft.apk",
                  "browser_download_url": "https://github.com/natish/court/releases/download/v9.9/draft.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(UpdateManifestParser.parseGitHubLatestReleaseJson(draftJson))
    }

    @Test
    fun repositoryDetectsUpdateAvailableAndUpToDateScenarios() = runTest {
        val cacheDir = tempFolder.newFolder("updates_check")
        val releaseUrl = "https://github.com/natish/court/releases/latest/download/version.json"

        // 1. Update available
        val newerRepo = AppUpdateRepository(
            transport = FakeUpdateTransport(
                textResponses = mapOf(
                    releaseUrl to HttpTextResponse(
                        200,
                        """{"versionCode":2,"versionName":"1.1","apkUrl":"https://github.com/natish/court/releases/download/v1.1/app.apk","releaseNotes":"New release"}"""
                    )
                )
            ),
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed
        )
        val avail = newerRepo.checkForUpdate(UpdateSettings(githubRepo = "natish/court"))
        assertTrue(avail is UpdateCheckOutcome.UpdateAvailable)
        assertEquals("1.1", (avail as UpdateCheckOutcome.UpdateAvailable).manifest.versionName)

        // 2. Same or older version -> UpToDate
        val sameRepo = AppUpdateRepository(
            transport = FakeUpdateTransport(
                textResponses = mapOf(
                    releaseUrl to HttpTextResponse(
                        200,
                        """{"versionCode":1,"versionName":"1.0","apkUrl":"https://github.com/natish/court/releases/download/v1.0/app.apk","releaseNotes":"Current"}"""
                    )
                )
            ),
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed
        )
        val upToDate = sameRepo.checkForUpdate(UpdateSettings(githubRepo = "natish/court"))
        assertTrue(upToDate is UpdateCheckOutcome.UpToDate)

        // 3. Unconfigured repo -> NotConfigured
        val notConfigured = sameRepo.checkForUpdate(UpdateSettings())
        assertTrue(notConfigured is UpdateCheckOutcome.NotConfigured)
    }

    @Test
    fun repositoryHandlesNetworkErrorsUnavailableReleasesInterruptedAndInvalidDownloads() = runTest {
        val cacheDir = tempFolder.newFolder("updates_errors")
        val settings = UpdateSettings(githubRepo = "natish/court")

        // 1. Network error on check
        val offlineRepo = AppUpdateRepository(
            transport = FakeUpdateTransport(textException = IOException("Connection timed out")),
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed
        )
        val netErr = offlineRepo.checkForUpdate(settings)
        assertTrue(netErr is UpdateCheckOutcome.Error)

        // 2. Unavailable release (404 across release/api/raw endpoints)
        val missingRepo = AppUpdateRepository(
            transport = FakeUpdateTransport(textResponses = emptyMap()),
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed
        )
        val missingErr = missingRepo.checkForUpdate(settings)
        assertTrue(missingErr is UpdateCheckOutcome.Error)

        val validManifest = UpdateManifest(
            versionCode = 2L,
            versionName = "1.1",
            apkUrl = "https://github.com/natish/court/releases/download/v1.1/app.apk",
            releaseNotes = "Update"
        )

        // 3. Interrupted download -> returns Error and removes partial file
        val interruptedRepo = AppUpdateRepository(
            transport = FakeUpdateTransport { _, dest, progress ->
                dest.writeText("partial-bytes")
                progress(50L, 100L)
                throw IOException("Socket closed")
            },
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed
        )
        val interrupted = interruptedRepo.downloadAndVerifyUpdate(validManifest, { _, _ -> }, {})
        assertTrue(interrupted is UpdateDownloadOutcome.Error)
        assertEquals(0, cacheDir.listFiles()?.size ?: 0)

        // 4. Cancelled download -> returns Cancelled and cleans up
        val cancelledRepo = AppUpdateRepository(
            transport = FakeUpdateTransport { _, dest, _ ->
                dest.writeText("partial")
                throw CancellationException("User cancelled")
            },
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed
        )
        val cancelled = cancelledRepo.downloadAndVerifyUpdate(validManifest, { _, _ -> }, {})
        assertTrue(cancelled is UpdateDownloadOutcome.Cancelled)
        assertEquals(0, cacheDir.listFiles()?.size ?: 0)

        // 5. Invalid APK verification (wrong package/signature/corrupt) -> returns Error and deletes bad APK
        val invalidApkRepo = AppUpdateRepository(
            transport = FakeUpdateTransport { _, dest, progress ->
                dest.writeBytes(byteArrayOf(0x00, 0x01, 0x02))
                progress(3L, 3L)
            },
            apkVerifier = FakeApkVerifier(
                ApkVerificationResult.Invalid("APK package does not match this app.")
            ),
            updatesCacheDir = cacheDir,
            installedVersion = installed
        )
        val invalidOutcome = invalidApkRepo.downloadAndVerifyUpdate(validManifest, { _, _ -> }, {})
        assertTrue(invalidOutcome is UpdateDownloadOutcome.Error)
        assertEquals("APK package does not match this app.", (invalidOutcome as UpdateDownloadOutcome.Error).message)
        assertEquals(0, cacheDir.listFiles()?.size ?: 0)

        // 6. Untrusted APK URL -> blocked without downloading
        val badUrlManifest = validManifest.copy(apkUrl = "https://evil.com/fake.apk")
        val blocked = invalidApkRepo.downloadAndVerifyUpdate(badUrlManifest, { _, _ -> }, {})
        assertTrue(blocked is UpdateDownloadOutcome.Error)
    }

    @Test
    fun repositoryDetectsOfficialMunu917ReleaseV11AndStopsRePromptingOnceInstalled() = runTest {
        val cacheDir = tempFolder.newFolder("updates_v11")
        val releaseManifestUrl = "https://github.com/munu917/natish-card-game/releases/latest/download/version.json"
        val releaseJson = """
            {
              "versionCode": 2,
              "versionName": "1.1",
              "apkUrl": "https://github.com/munu917/natish-card-game/releases/download/v1.1/Natish-Card-Game-v1.1.apk",
              "releaseNotes": "- Joker rules corrected.\n- Naresh Court solo-hand rules added.\n- NC first-trick Joker and Spade-following rules added.\n- In-app update support added.",
              "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
            }
        """.trimIndent()

        val transport = FakeUpdateTransport(
            textResponses = mapOf(releaseManifestUrl to HttpTextResponse(200, releaseJson)),
            downloadBehavior = { _, dest, progress ->
                dest.writeBytes(ByteArray(2048))
                progress(2048L, 2048L)
            }
        )

        val repoForV10 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed // v1.0, code 1
        )
        val outcomeV10 = repoForV10.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV10 is UpdateCheckOutcome.UpdateAvailable)
        val manifest = (outcomeV10 as UpdateCheckOutcome.UpdateAvailable).manifest
        assertEquals(2L, manifest.versionCode)
        assertEquals("1.1", manifest.versionName)

        val dlOutcome = repoForV10.downloadAndVerifyUpdate(manifest, { _, _ -> }, {})
        assertTrue(dlOutcome is UpdateDownloadOutcome.Verified)

        val repoForV11 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 2L, versionName = "1.1")
        )
        val outcomeV11 = repoForV11.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV11 is UpdateCheckOutcome.UpToDate)
    }

    @Test
    fun repositoryDetectsOfficialMunu917ReleaseV12FromV11AndStopsRePromptingOnceInstalled() = runTest {
        val cacheDir = tempFolder.newFolder("updates_v12")
        val releaseManifestUrl = "https://github.com/munu917/natish-card-game/releases/latest/download/version.json"
        val releaseJson = """
            {
              "versionCode": 3,
              "versionName": "1.2",
              "apkUrl": "https://github.com/munu917/natish-card-game/releases/download/v1.2/Natish-Card-Game-v1.2.apk",
              "releaseNotes": "- Automatic update retry.\n- NATISH branding.",
              "sha256": ""
            }
        """.trimIndent()

        val transport = FakeUpdateTransport(
            textResponses = mapOf(releaseManifestUrl to HttpTextResponse(200, releaseJson)),
            downloadBehavior = { _, dest, progress ->
                dest.writeBytes(ByteArray(2048))
                progress(2048L, 2048L)
            }
        )

        val repoForV11 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 2L, versionName = "1.1")
        )
        val outcomeV11 = repoForV11.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV11 is UpdateCheckOutcome.UpdateAvailable)
        val manifest = (outcomeV11 as UpdateCheckOutcome.UpdateAvailable).manifest
        assertEquals(3L, manifest.versionCode)
        assertEquals("1.2", manifest.versionName)
        assertEquals(
            "https://github.com/munu917/natish-card-game/releases/download/v1.2/Natish-Card-Game-v1.2.apk",
            manifest.apkUrl
        )

        val dlOutcome = repoForV11.downloadAndVerifyUpdate(manifest, { _, _ -> }, {})
        assertTrue(dlOutcome is UpdateDownloadOutcome.Verified)

        val repoForV12 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 3L, versionName = "1.2")
        )
        val outcomeV12 = repoForV12.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV12 is UpdateCheckOutcome.UpToDate)
    }

    @Test
    fun repositoryDetectsOfficialMunu917ReleaseV13FromV12AndStopsRePromptingOnceInstalled() = runTest {
        val cacheDir = tempFolder.newFolder("updates_v13")
        val releaseManifestUrl = "https://github.com/munu917/natish-card-game/releases/latest/download/version.json"
        val releaseJson = """
            {
              "versionCode": 4,
              "versionName": "1.3",
              "apkUrl": "https://github.com/munu917/natish-card-game/releases/download/v1.3/Natish-Card-Game-v1.3.apk",
              "releaseNotes": "- Joker and UI polish.",
              "sha256": ""
            }
        """.trimIndent()

        val transport = FakeUpdateTransport(
            textResponses = mapOf(releaseManifestUrl to HttpTextResponse(200, releaseJson)),
            downloadBehavior = { _, dest, progress ->
                dest.writeBytes(ByteArray(2048))
                progress(2048L, 2048L)
            }
        )

        val repoForV12 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 3L, versionName = "1.2")
        )
        val outcomeV12 = repoForV12.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV12 is UpdateCheckOutcome.UpdateAvailable)
        val manifest = (outcomeV12 as UpdateCheckOutcome.UpdateAvailable).manifest
        assertEquals(4L, manifest.versionCode)
        assertEquals("1.3", manifest.versionName)
        assertEquals(
            "https://github.com/munu917/natish-card-game/releases/download/v1.3/Natish-Card-Game-v1.3.apk",
            manifest.apkUrl
        )

        val dlOutcome = repoForV12.downloadAndVerifyUpdate(manifest, { _, _ -> }, {})
        assertTrue(dlOutcome is UpdateDownloadOutcome.Verified)

        val repoForV13 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 4L, versionName = "1.3")
        )
        val outcomeV13 = repoForV13.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV13 is UpdateCheckOutcome.UpToDate)
    }

    @Test
    fun repositoryDetectsOfficialMunu917ReleaseV14FromV13AndStopsRePromptingOnceInstalled() = runTest {
        val cacheDir = tempFolder.newFolder("updates_v14")
        val releaseManifestUrl = "https://github.com/munu917/natish-card-game/releases/latest/download/version.json"
        val releaseJson = """
            {
              "versionCode": 5,
              "versionName": "1.4",
              "apkUrl": "https://github.com/munu917/natish-card-game/releases/download/v1.4/Natish-Card-Game-v1.4.apk",
              "releaseNotes": "- In-app updater hardening.",
              "sha256": ""
            }
        """.trimIndent()

        val transport = FakeUpdateTransport(
            textResponses = mapOf(releaseManifestUrl to HttpTextResponse(200, releaseJson)),
            downloadBehavior = { _, dest, progress ->
                dest.writeBytes(ByteArray(2048))
                progress(2048L, 2048L)
            }
        )

        val repoForV13 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 4L, versionName = "1.3")
        )
        val outcomeV13 = repoForV13.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV13 is UpdateCheckOutcome.UpdateAvailable)
        val manifest = (outcomeV13 as UpdateCheckOutcome.UpdateAvailable).manifest
        assertEquals(5L, manifest.versionCode)
        assertEquals("1.4", manifest.versionName)
        assertEquals(
            "https://github.com/munu917/natish-card-game/releases/download/v1.4/Natish-Card-Game-v1.4.apk",
            manifest.apkUrl
        )

        val dlOutcome = repoForV13.downloadAndVerifyUpdate(manifest, { _, _ -> }, {})
        assertTrue(dlOutcome is UpdateDownloadOutcome.Verified)

        val repoForV14 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 5L, versionName = "1.4")
        )
        val outcomeV14 = repoForV14.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV14 is UpdateCheckOutcome.UpToDate)
    }

    @Test
    fun repositoryDetectsOfficialMunu917ReleaseV20FromV14AndStopsRePromptingOnceInstalled() = runTest {
        val cacheDir = tempFolder.newFolder("updates_v20")
        val releaseManifestUrl = "https://github.com/munu917/natish-card-game/releases/latest/download/version.json"
        val releaseJson = """
            {
              "versionCode": 6,
              "versionName": "2.0",
              "apkUrl": "https://github.com/munu917/natish-card-game/releases/download/v2.0/Natish-Card-Game-v2.0.apk",
              "releaseNotes": "- Version 2.0 graphical overhaul and Trump refinement.",
              "sha256": ""
            }
        """.trimIndent()

        val transport = FakeUpdateTransport(
            textResponses = mapOf(releaseManifestUrl to HttpTextResponse(200, releaseJson)),
            downloadBehavior = { _, dest, progress ->
                dest.writeBytes(ByteArray(2048))
                progress(2048L, 2048L)
            }
        )

        val repoForV14 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 5L, versionName = "1.4")
        )
        val outcomeV14 = repoForV14.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV14 is UpdateCheckOutcome.UpdateAvailable)
        val manifest = (outcomeV14 as UpdateCheckOutcome.UpdateAvailable).manifest
        assertEquals(6L, manifest.versionCode)
        assertEquals("2.0", manifest.versionName)
        assertEquals(
            "https://github.com/munu917/natish-card-game/releases/download/v2.0/Natish-Card-Game-v2.0.apk",
            manifest.apkUrl
        )

        val dlOutcome = repoForV14.downloadAndVerifyUpdate(manifest, { _, _ -> }, {})
        assertTrue(dlOutcome is UpdateDownloadOutcome.Verified)

        val repoForV20 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 6L, versionName = "2.0")
        )
        val outcomeV20 = repoForV20.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV20 is UpdateCheckOutcome.UpToDate)
    }

    @Test
    fun repositoryDetectsOfficialMunu917ReleaseV21FromV20AndStopsRePromptingOnceInstalled() = runTest {
        val cacheDir = tempFolder.newFolder("updates_v21")
        val releaseManifestUrl = "https://github.com/munu917/natish-card-game/releases/latest/download/version.json"
        val releaseJson = """
            {
              "versionCode": 7,
              "versionName": "2.1",
              "apkUrl": "https://github.com/munu917/natish-card-game/releases/download/v2.1/Natish-Card-Game-v2.1.apk",
              "releaseNotes": "- Offline Guest Mode, Account & Privacy Controls, and 60 FPS optimizations."
            }
        """.trimIndent()

        val transport = FakeUpdateTransport(
            textResponses = mapOf(releaseManifestUrl to HttpTextResponse(200, releaseJson)),
            downloadBehavior = { _, dest, progress ->
                dest.writeBytes(ByteArray(2048))
                progress(2048L, 2048L)
            }
        )

        val repoForV20 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 6L, versionName = "2.0")
        )
        val outcomeV20 = repoForV20.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV20 is UpdateCheckOutcome.UpdateAvailable)
        val manifest = (outcomeV20 as UpdateCheckOutcome.UpdateAvailable).manifest
        assertEquals(7L, manifest.versionCode)
        assertEquals("2.1", manifest.versionName)
        assertEquals(
            "https://github.com/munu917/natish-card-game/releases/download/v2.1/Natish-Card-Game-v2.1.apk",
            manifest.apkUrl
        )

        val dlOutcome = repoForV20.downloadAndVerifyUpdate(manifest, { _, _ -> }, {})
        assertTrue(dlOutcome is UpdateDownloadOutcome.Verified)

        val repoForV21 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 7L, versionName = "2.1")
        )
        val outcomeV21 = repoForV21.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV21 is UpdateCheckOutcome.UpToDate)
    }

    @Test
    fun repositoryDetectsOfficialMunu917ReleaseV30FromV21AndStopsRePromptingOnceInstalled() = runTest {
        val cacheDir = tempFolder.newFolder("updates_v30")
        val releaseManifestUrl = "https://github.com/munu917/natish-card-game/releases/latest/download/version.json"
        val manifestFile = listOf(File("version.json"), File("../version.json")).firstOrNull { it.exists() }
        assertNotNull("Expected root version.json to exist", manifestFile)
        val releaseJson = manifestFile!!.readText()

        val transport = FakeUpdateTransport(
            textResponses = mapOf(releaseManifestUrl to HttpTextResponse(200, releaseJson)),
            downloadBehavior = { _, dest, progress ->
                dest.writeBytes(ByteArray(2048))
                progress(2048L, 2048L)
            }
        )

        val repoForV21 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 7L, versionName = "2.1")
        )
        val outcomeV21 = repoForV21.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV21 is UpdateCheckOutcome.UpdateAvailable)
        val manifest = (outcomeV21 as UpdateCheckOutcome.UpdateAvailable).manifest
        assertEquals(8L, manifest.versionCode)
        assertEquals("3.0", manifest.versionName)
        assertEquals(
            "https://github.com/munu917/natish-card-game/releases/download/v3.0/Natish-Card-Game-v3.0.apk",
            manifest.apkUrl
        )

        val dlOutcome = repoForV21.downloadAndVerifyUpdate(manifest, { _, _ -> }, {})
        assertTrue(dlOutcome is UpdateDownloadOutcome.Verified)

        val repoForV30 = AppUpdateRepository(
            transport = transport,
            apkVerifier = FakeApkVerifier(ApkVerificationResult.Valid),
            updatesCacheDir = cacheDir,
            installedVersion = installed.copy(versionCode = 8L, versionName = "3.0")
        )
        val outcomeV30 = repoForV30.checkForUpdate(UpdateSettings(githubRepo = "munu917/natish-card-game"))
        assertTrue(outcomeV30 is UpdateCheckOutcome.UpToDate)
    }
}
