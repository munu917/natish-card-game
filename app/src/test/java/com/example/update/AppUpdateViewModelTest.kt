package com.example.update

import com.example.ui.viewmodel.AppUpdateViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.UnknownHostException

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    private val installedV10 = InstalledAppVersion(
        packageName = "com.aistudio.courtpiece.krmvxq",
        versionCode = 1L,
        versionName = "1.0"
    )

    private val installedV11 = InstalledAppVersion(
        packageName = "com.aistudio.courtpiece.krmvxq",
        versionCode = 2L,
        versionName = "1.1"
    )

    private val releaseV11ManifestUrl =
        "https://github.com/munu917/natish-card-game/releases/latest/download/version.json"

    private val v11ManifestJson = """
        {
          "versionCode": 2,
          "versionName": "1.1",
          "apkUrl": "https://github.com/munu917/natish-card-game/releases/download/v1.1/Natish-Card-Game-v1.1.apk",
          "releaseNotes": "- Joker rules corrected.\n- Naresh Court solo-hand rules added.",
          "sha256": "0747cf4526e6cdfd582bc2fe75ab5f1442026a45bb40b5bff1a2f5afe98f237b"
        }
    """.trimIndent()

    private val v12ManifestJson = """
        {
          "versionCode": 3,
          "versionName": "1.2",
          "apkUrl": "https://github.com/munu917/natish-card-game/releases/download/v1.2/Natish-Card-Game-v1.2.apk",
          "releaseNotes": "- Performance improvements."
        }
    """.trimIndent()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val installedV12 = InstalledAppVersion(
        packageName = "com.aistudio.courtpiece.krmvxq",
        versionCode = 3L,
        versionName = "1.2"
    )

    private val v13ManifestJson = """
        {
          "versionCode": 4,
          "versionName": "1.3",
          "apkUrl": "https://github.com/munu917/natish-card-game/releases/download/v1.3/Natish-Card-Game-v1.3.apk",
          "releaseNotes": "- Fixed Joker and illegal-move feedback."
        }
    """.trimIndent()

    private val installedV13 = InstalledAppVersion(
        packageName = "com.aistudio.courtpiece.krmvxq",
        versionCode = 4L,
        versionName = "1.3"
    )

    private val v14ManifestJson = """
        {
          "versionCode": 5,
          "versionName": "1.4",
          "apkUrl": "https://github.com/munu917/natish-card-game/releases/download/v1.4/Natish-Card-Game-v1.4.apk",
          "releaseNotes": "- Reliable in-app public GitHub APK updater."
        }
    """.trimIndent()

    private class FakeSettingsSource(
        initialSettings: UpdateSettings = UpdateSettings(githubRepo = "munu917/natish-card-game")
    ) : UpdateSettingsSource {
        private val flow = MutableStateFlow(initialSettings)
        override val settingsFlow: Flow<UpdateSettings> = flow
        override suspend fun getSettings(): UpdateSettings = flow.value
        override suspend fun saveSettings(
            githubRepoInput: String,
            customManifestUrlInput: String
        ): Result<UpdateSettings> {
            val updated = UpdateSettings(githubRepoInput, customManifestUrlInput)
            flow.value = updated
            return Result.success(updated)
        }
    }

    private class RecordingUpdateTransport(
        var handler: suspend (url: String) -> HttpTextResponse
    ) : UpdateTransport {
        var textRequestCount = 0
            private set
        var downloadRequestCount = 0
            private set
        var downloadHandler: suspend (
            url: String,
            destinationFile: File,
            onProgress: (Long, Long) -> Unit
        ) -> Unit = { _, destinationFile, onProgress ->
            onProgress(0L, 4096L)
            onProgress(2048L, 4096L)
            destinationFile.parentFile?.mkdirs()
            destinationFile.writeBytes(ByteArray(4096))
            onProgress(4096L, 4096L)
        }

        override suspend fun getText(url: String, acceptHeader: String): HttpTextResponse {
            textRequestCount++
            return handler(url)
        }

        override suspend fun downloadFile(
            url: String,
            destinationFile: File,
            onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
        ) {
            downloadRequestCount++
            downloadHandler(url, destinationFile, onProgress)
        }
    }

    private class PassingApkVerifier : ApkVerifier {
        override fun verifyApk(
            apkFile: File,
            expectedManifest: UpdateManifest,
            installedVersion: InstalledAppVersion
        ): ApkVerificationResult = ApkVerificationResult.Valid
    }

    @Test
    fun offlineStartupSkipsFailedPopupAndRetriesAutomaticallyWhenConnectivityRestored() = runTest(testDispatcher) {
        var connected = false
        val connectivity = MutableStateFlow(false)
        val transport = RecordingUpdateTransport { url ->
            if (url == releaseV11ManifestUrl) {
                HttpTextResponse(200, v11ManifestJson)
            } else {
                HttpTextResponse(404, "")
            }
        }
        val repo = AppUpdateRepository(
            transport = transport,
            apkVerifier = PassingApkVerifier(),
            updatesCacheDir = tempFolder.newFolder("offline_startup"),
            installedVersion = installedV10
        )

        val viewModel = AppUpdateViewModel(
            repository = repo,
            settingsStore = FakeSettingsSource(),
            installedVersion = installedV10,
            canRequestPackageInstalls = { true },
            connectivityFlow = connectivity,
            isNetworkConnected = { connected }
        )

        // Offline startup
        viewModel.checkOnLaunchIfNeeded()
        advanceUntilIdle()

        assertEquals(0, transport.textRequestCount)
        assertFalse(viewModel.uiState.value.showUpdateDialog)
        assertNull(viewModel.uiState.value.availableManifest)
        assertNull(viewModel.uiState.value.errorMessage)

        // Connectivity restored -> automatic retry finds v1.1
        connected = true
        connectivity.value = true
        advanceUntilIdle()

        assertEquals(1, transport.textRequestCount)
        assertTrue(viewModel.uiState.value.showUpdateDialog)
        assertNotNull(viewModel.uiState.value.availableManifest)
        assertEquals("1.1", viewModel.uiState.value.availableManifest?.versionName)
        assertEquals(2L, viewModel.uiState.value.availableManifest?.versionCode)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun transientNetworkErrorAtLaunchDoesNotShowErrorPopupAndRetriesWhenConnectivityRestored() = runTest(testDispatcher) {
        var shouldFailNetwork = true
        val connectivity = MutableStateFlow(true)
        val transport = RecordingUpdateTransport { url ->
            if (shouldFailNetwork) {
                throw UnknownHostException("github.com")
            }
            if (url == releaseV11ManifestUrl) {
                HttpTextResponse(200, v11ManifestJson)
            } else {
                HttpTextResponse(404, "")
            }
        }
        val repo = AppUpdateRepository(
            transport = transport,
            apkVerifier = PassingApkVerifier(),
            updatesCacheDir = tempFolder.newFolder("transient_error"),
            installedVersion = installedV10
        )

        val viewModel = AppUpdateViewModel(
            repository = repo,
            settingsStore = FakeSettingsSource(),
            installedVersion = installedV10,
            canRequestPackageInstalls = { true },
            connectivityFlow = connectivity,
            isNetworkConnected = { true }
        )

        viewModel.checkOnLaunchIfNeeded()
        advanceUntilIdle()

        assertEquals(1, transport.textRequestCount)
        assertFalse(viewModel.uiState.value.showUpdateDialog)
        assertNull(viewModel.uiState.value.errorMessage)

        // Network drops and reconnects cleanly -> automatic retry detects v1.1
        connectivity.value = false
        advanceUntilIdle()
        shouldFailNetwork = false
        connectivity.value = true
        advanceUntilIdle()

        assertEquals(2, transport.textRequestCount)
        assertTrue(viewModel.uiState.value.showUpdateDialog)
        assertEquals("1.1", viewModel.uiState.value.availableManifest?.versionName)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun preventsDuplicateSimultaneousChecksAndSkipsAutoRecheckAfterCompletion() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        val connectivity = MutableStateFlow(true)
        val transport = RecordingUpdateTransport { url ->
            gate.await()
            if (url == releaseV11ManifestUrl) {
                HttpTextResponse(200, v11ManifestJson)
            } else {
                HttpTextResponse(404, "")
            }
        }
        val repo = AppUpdateRepository(
            transport = transport,
            apkVerifier = PassingApkVerifier(),
            updatesCacheDir = tempFolder.newFolder("no_duplicates"),
            installedVersion = installedV10
        )

        val viewModel = AppUpdateViewModel(
            repository = repo,
            settingsStore = FakeSettingsSource(),
            installedVersion = installedV10,
            canRequestPackageInstalls = { true },
            connectivityFlow = connectivity,
            isNetworkConnected = { true }
        )

        // Trigger multiple concurrent launch checks while first request is still suspended
        viewModel.checkOnLaunchIfNeeded()
        viewModel.checkOnLaunchIfNeeded()
        viewModel.checkOnLaunchIfNeeded()
        testDispatcher.scheduler.runCurrent()

        assertEquals(1, transport.textRequestCount)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, transport.textRequestCount)
        assertTrue(viewModel.uiState.value.showUpdateDialog)

        // Subsequent connectivity fluctuations or launch calls do not re-request once completed
        connectivity.value = false
        advanceUntilIdle()
        connectivity.value = true
        advanceUntilIdle()
        viewModel.checkOnLaunchIfNeeded()
        advanceUntilIdle()

        assertEquals(1, transport.textRequestCount)
    }

    @Test
    fun noUpdatePopupWhenAlreadyOnLatestVersionAndManualCheckStillWorks() = runTest(testDispatcher) {
        var manifestJson = v11ManifestJson
        val connectivity = MutableStateFlow(true)
        val transport = RecordingUpdateTransport { url ->
            if (url == releaseV11ManifestUrl) {
                HttpTextResponse(200, manifestJson)
            } else {
                HttpTextResponse(404, "")
            }
        }
        val repo = AppUpdateRepository(
            transport = transport,
            apkVerifier = PassingApkVerifier(),
            updatesCacheDir = tempFolder.newFolder("up_to_date"),
            installedVersion = installedV11
        )

        val viewModel = AppUpdateViewModel(
            repository = repo,
            settingsStore = FakeSettingsSource(),
            installedVersion = installedV11,
            canRequestPackageInstalls = { true },
            connectivityFlow = connectivity,
            isNetworkConnected = { true }
        )

        // Launch check sees v1.1 matches installed v1.1 -> no popup
        viewModel.checkOnLaunchIfNeeded()
        advanceUntilIdle()

        assertEquals(1, transport.textRequestCount)
        assertFalse(viewModel.uiState.value.showUpdateDialog)
        assertNull(viewModel.uiState.value.availableManifest)
        assertNull(viewModel.uiState.value.errorMessage)

        // Later a new release v1.2 is published; manual Settings -> Check for Updates still works
        manifestJson = v12ManifestJson
        viewModel.checkManually()
        advanceUntilIdle()

        assertEquals(2, transport.textRequestCount)
        assertTrue(viewModel.uiState.value.showUpdateDialog)
        assertEquals("1.2", viewModel.uiState.value.availableManifest?.versionName)
        assertFalse(viewModel.uiState.value.isChecking)
    }

    @Test
    fun v12ToV13DownloadReportsProgressVerifiesApkAndEmitsInstallOrPermissionFlow() = runTest(testDispatcher) {
        var installPermissionGranted = false
        val connectivity = MutableStateFlow(true)
        val transport = RecordingUpdateTransport { url ->
            if (url == releaseV11ManifestUrl) {
                HttpTextResponse(200, v13ManifestJson)
            } else {
                HttpTextResponse(404, "")
            }
        }
        val repo = AppUpdateRepository(
            transport = transport,
            apkVerifier = PassingApkVerifier(),
            updatesCacheDir = tempFolder.newFolder("v12_to_v13"),
            installedVersion = installedV12,
            ioDispatcher = testDispatcher
        )

        val viewModel = AppUpdateViewModel(
            repository = repo,
            settingsStore = FakeSettingsSource(),
            installedVersion = installedV12,
            canRequestPackageInstalls = { installPermissionGranted },
            connectivityFlow = connectivity,
            isNetworkConnected = { true },
            ioDispatcher = testDispatcher
        )

        viewModel.checkOnLaunchIfNeeded()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showUpdateDialog)
        assertEquals("1.3", viewModel.uiState.value.availableManifest?.versionName)

        val emittedInstalls = mutableListOf<File>()
        val collectJob = launch {
            viewModel.installEvents.collect { emittedInstalls.add(it) }
        }

        // Start download while install permission is not yet granted
        viewModel.startUpdateDownload()
        advanceUntilIdle()

        assertEquals(1, transport.downloadRequestCount)
        assertFalse(viewModel.uiState.value.isDownloading)
        assertFalse(viewModel.uiState.value.isVerifying)
        assertEquals(4096L, viewModel.uiState.value.downloadedBytes)
        assertEquals(4096L, viewModel.uiState.value.totalBytes)
        assertEquals(1.0f, viewModel.uiState.value.downloadProgress ?: 0f, 0.0001f)
        assertTrue(viewModel.uiState.value.showPermissionExplanation)
        assertNull(viewModel.uiState.value.errorMessage)
        assertTrue(emittedInstalls.isEmpty())

        // User grants install permission and returns from Settings
        installPermissionGranted = true
        viewModel.onPermissionSettingsReturned()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showPermissionExplanation)
        assertEquals(1, emittedInstalls.size)
        assertTrue(emittedInstalls.first().exists() && emittedInstalls.first().length() == 4096L)

        // User cancels installer -> game remains alive without errors or repeated popup
        viewModel.onInstallerReturned()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.showUpdateDialog)
        assertNull(viewModel.uiState.value.errorMessage)

        collectJob.cancel()
    }

    @Test
    fun failedDownloadShowsRetryAndDoesNotRepeatPopupAutomatically() = runTest(testDispatcher) {
        var shouldFailDownload = true
        val connectivity = MutableStateFlow(true)
        val transport = RecordingUpdateTransport { url ->
            if (url == releaseV11ManifestUrl) {
                HttpTextResponse(200, v13ManifestJson)
            } else {
                HttpTextResponse(404, "")
            }
        }
        transport.downloadHandler = { _, destinationFile, onProgress ->
            if (shouldFailDownload) {
                throw java.io.IOException("Connection reset while downloading APK")
            }
            onProgress(0L, 4096L)
            destinationFile.parentFile?.mkdirs()
            destinationFile.writeBytes(ByteArray(4096))
            onProgress(4096L, 4096L)
        }
        val repo = AppUpdateRepository(
            transport = transport,
            apkVerifier = PassingApkVerifier(),
            updatesCacheDir = tempFolder.newFolder("retry_flow"),
            installedVersion = installedV12,
            ioDispatcher = testDispatcher
        )

        val viewModel = AppUpdateViewModel(
            repository = repo,
            settingsStore = FakeSettingsSource(),
            installedVersion = installedV12,
            canRequestPackageInstalls = { true },
            connectivityFlow = connectivity,
            isNetworkConnected = { true },
            ioDispatcher = testDispatcher
        )

        viewModel.checkOnLaunchIfNeeded()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showUpdateDialog)

        // Tap Update Now -> download fails
        viewModel.startUpdateDownload()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isDownloading)
        assertFalse(viewModel.uiState.value.showUpdateDialog)
        assertNotNull(viewModel.uiState.value.errorMessage)
        assertTrue(viewModel.uiState.value.canRetryDownload)

        // Connectivity fluctuation and launch check must NOT repeatedly show update popup
        connectivity.value = false
        advanceUntilIdle()
        connectivity.value = true
        advanceUntilIdle()
        viewModel.checkOnLaunchIfNeeded()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.showUpdateDialog)

        // Tapping Retry succeeds and emits verified APK for install
        val emitted = async { viewModel.installEvents.first() }
        shouldFailDownload = false
        viewModel.retryUpdateDownload()
        advanceUntilIdle()

        val installedFile = emitted.await()
        assertTrue(installedFile.exists())
        assertNull(viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.canRetryDownload)
        val status = viewModel.uiState.value.lastStatusMessage.orEmpty()
        assertFalse(status.contains("installed successfully", ignoreCase = true))
    }

    @Test
    fun cancelDuringDownloadCleansPartialFilesAndKeepsGameRunning() = runTest(testDispatcher) {
        val downloadGate = CompletableDeferred<Unit>()
        val cacheDir = tempFolder.newFolder("cancel_download")
        val transport = RecordingUpdateTransport { url ->
            if (url == releaseV11ManifestUrl) {
                HttpTextResponse(200, v13ManifestJson)
            } else {
                HttpTextResponse(404, "")
            }
        }
        transport.downloadHandler = { _, destinationFile, onProgress ->
            onProgress(0L, 4096L)
            destinationFile.parentFile?.mkdirs()
            destinationFile.writeBytes(ByteArray(512))
            onProgress(512L, 4096L)
            downloadGate.await()
        }
        val repo = AppUpdateRepository(
            transport = transport,
            apkVerifier = PassingApkVerifier(),
            updatesCacheDir = cacheDir,
            installedVersion = installedV12,
            ioDispatcher = testDispatcher
        )

        val viewModel = AppUpdateViewModel(
            repository = repo,
            settingsStore = FakeSettingsSource(),
            installedVersion = installedV12,
            canRequestPackageInstalls = { true },
            connectivityFlow = MutableStateFlow(true),
            isNetworkConnected = { true },
            ioDispatcher = testDispatcher
        )

        viewModel.checkOnLaunchIfNeeded()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showUpdateDialog)

        viewModel.startUpdateDownload()
        testDispatcher.scheduler.runCurrent()
        assertTrue(viewModel.uiState.value.isDownloading)

        viewModel.cancelDownload()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isDownloading)
        assertFalse(viewModel.uiState.value.isVerifying)
        assertFalse(viewModel.uiState.value.showUpdateDialog)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(0, cacheDir.listFiles()?.size ?: 0)
        assertEquals("Update download cancelled.", viewModel.uiState.value.lastStatusMessage)
    }

    @Test
    fun v13ToV14UpdateFlowDetectsPublicReleaseDownloadsAndEmitsInstallEvent() = runTest(testDispatcher) {
        val transport = RecordingUpdateTransport { url ->
            if (url == releaseV11ManifestUrl) {
                HttpTextResponse(200, v14ManifestJson)
            } else {
                HttpTextResponse(404, "")
            }
        }
        val repo = AppUpdateRepository(
            transport = transport,
            apkVerifier = PassingApkVerifier(),
            updatesCacheDir = tempFolder.newFolder("v13_to_v14"),
            installedVersion = installedV13,
            ioDispatcher = testDispatcher
        )

        val viewModel = AppUpdateViewModel(
            repository = repo,
            settingsStore = FakeSettingsSource(),
            installedVersion = installedV13,
            canRequestPackageInstalls = { true },
            connectivityFlow = MutableStateFlow(true),
            isNetworkConnected = { true },
            ioDispatcher = testDispatcher
        )

        viewModel.checkOnLaunchIfNeeded()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showUpdateDialog)
        assertEquals("1.4", viewModel.uiState.value.availableManifest?.versionName)
        assertEquals(5L, viewModel.uiState.value.availableManifest?.versionCode)

        val emitted = async { viewModel.installEvents.first() }
        viewModel.startUpdateDownload()
        advanceUntilIdle()

        val apkFile = emitted.await()
        assertTrue(apkFile.exists())
        assertEquals(1, transport.downloadRequestCount)
        assertFalse(viewModel.uiState.value.isDownloading)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun disabledSelfUpdateSkipsLaunchAndManualChecks() = runTest(testDispatcher) {
        val transport = RecordingUpdateTransport {
            HttpTextResponse(200, v14ManifestJson)
        }
        val repo = AppUpdateRepository(
            transport = transport,
            apkVerifier = PassingApkVerifier(),
            updatesCacheDir = tempFolder.newFolder("disabled_self_update"),
            installedVersion = installedV13,
            ioDispatcher = testDispatcher
        )

        val viewModel = AppUpdateViewModel(
            repository = repo,
            settingsStore = FakeSettingsSource(),
            installedVersion = installedV13,
            canRequestPackageInstalls = { true },
            connectivityFlow = MutableStateFlow(true),
            isNetworkConnected = { true },
            ioDispatcher = testDispatcher,
            enableSelfUpdate = false
        )

        viewModel.checkOnLaunchIfNeeded()
        viewModel.checkManually()
        advanceUntilIdle()

        assertEquals(0, transport.textRequestCount)
        assertFalse(viewModel.uiState.value.showUpdateDialog)
        assertFalse(viewModel.uiState.value.isChecking)
        assertNull(viewModel.uiState.value.availableManifest)
    }
}
