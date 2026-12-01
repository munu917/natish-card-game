package com.example.update

import com.example.ui.viewmodel.AppUpdateViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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

        override suspend fun getText(url: String, acceptHeader: String): HttpTextResponse {
            textRequestCount++
            return handler(url)
        }

        override suspend fun downloadFile(
            url: String,
            destinationFile: File,
            onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
        ) {
            destinationFile.writeBytes(ByteArray(2048))
            onProgress(2048L, 2048L)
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
}
