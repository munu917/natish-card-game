package com.example

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.core.content.FileProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.auth.GuestProfile
import com.example.data.auth.GuestProfileStore
import com.example.data.auth.StartupAuthState
import com.example.data.auth.authStateFlow
import com.example.data.auth.findActivity
import com.example.data.auth.signOutUser
import com.example.data.auth.verifyPersistedSession
import com.example.data.model.UiState
import com.example.data.network.NetworkMonitor
import com.example.data.repository.CourtPieceRepository
import com.example.data.repository.QuickMatchRepository
import com.example.data.repository.RankingRepository
import com.example.data.repository.SocialRepository
import com.example.game.AdaptiveAiStore
import com.example.ui.components.PalaceCardRoomBackground
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BrandingSplashScreen
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.GameTableShowcaseScreen
import com.example.ui.screens.GuestLobbyScreen
import com.example.ui.screens.InstallPermissionExplanationDialog
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.OfflineGameTableScreen
import com.example.ui.screens.PrivacyPolicyDialog
import com.example.ui.screens.UpdateAvailableDialog
import com.example.ui.screens.UpdateDownloadProgressDialog
import com.example.ui.screens.UpdateErrorDialog
import com.example.ui.screens.WaitingRoomScreen
import com.example.ui.theme.CourtPieceTheme
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage
import com.example.ui.viewmodel.AppUpdateViewModel
import com.example.ui.viewmodel.LobbyViewModel
import com.example.ui.viewmodel.MultiplayerHubViewModel
import com.example.ui.viewmodel.RoomViewModel
import com.example.update.AndroidApkVerifier
import com.example.update.AppUpdateRepository
import com.example.update.GitHubHttpUpdateTransport
import com.example.update.InstalledAppVersion
import com.example.update.UpdateSettingsStore
import com.example.update.UpdateUiState
import com.example.voice.RoomVoiceEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

const val ROUTE_LOBBY = "lobby"
const val ROUTE_ROOM = "room/{roomId}"
const val ROUTE_OFFLINE_GAME = "offline/{playerCount}"
const val ROUTE_SHOWCASE = "table_showcase/{playerCount}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        enableEdgeToEdge()
        setContent {
            CourtPieceTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val appScope = rememberCoroutineScope()
    val enableSelfUpdate = BuildConfig.ENABLE_SELF_UPDATE
    val guestProfileStore = remember(context) { GuestProfileStore(context) }
    val guestProfile by guestProfileStore.profileFlow.collectAsStateWithLifecycle(
        initialValue = GuestProfile()
    )

    val updateViewModel: AppUpdateViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val installedVersion = InstalledAppVersion(
                    packageName = BuildConfig.APPLICATION_ID,
                    versionCode = BuildConfig.VERSION_CODE.toLong(),
                    versionName = BuildConfig.VERSION_NAME
                )
                val networkMonitor = NetworkMonitor(app)
                val updatesDir = File(app.cacheDir, "updates")
                val repository = AppUpdateRepository(
                    transport = GitHubHttpUpdateTransport(),
                    apkVerifier = AndroidApkVerifier(app),
                    updatesCacheDir = updatesDir,
                    installedVersion = installedVersion
                )
                AppUpdateViewModel(
                    repository = repository,
                    settingsStore = UpdateSettingsStore(app),
                    installedVersion = installedVersion,
                    canRequestPackageInstalls = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            app.packageManager.canRequestPackageInstalls()
                        } else {
                            true
                        }
                    },
                    connectivityFlow = networkMonitor.observeConnectivity(),
                    isNetworkConnected = { networkMonitor.isCurrentlyConnected() },
                    enableSelfUpdate = enableSelfUpdate
                )
            }
        }
    )

    val installPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        updateViewModel.onPermissionSettingsReturned()
    }

    val installApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        updateViewModel.onInstallerReturned()
    }

    LaunchedEffect(updateViewModel, enableSelfUpdate) {
        if (enableSelfUpdate) {
            updateViewModel.checkOnLaunchIfNeeded()
        }
    }

    LaunchedEffect(updateViewModel, enableSelfUpdate) {
        if (!enableSelfUpdate) return@LaunchedEffect
        updateViewModel.installEvents.collect { apkFile ->
            runCatching {
                if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
                    throw IllegalStateException("Downloaded APK file is missing or empty.")
                }
                val authority = "${context.packageName}.fileprovider"
                val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    putExtra(Intent.EXTRA_RETURN_RESULT, true)
                }
                installApkLauncher.launch(installIntent)
            }.onFailure { err ->
                updateViewModel.onInstallerLaunchFailed(
                    err.localizedMessage ?: "Unable to open Android package installer."
                )
            }
        }
    }

    var startupState by remember(auth) { mutableStateOf<StartupAuthState>(StartupAuthState.Checking) }
    var verifiedUid by remember(auth) { mutableStateOf<String?>(null) }
    var startupAuthError by remember(auth) { mutableStateOf<String?>(null) }
    var isInitialAuthEmission by remember(auth) { mutableStateOf(true) }
    var unauthOfflinePlayerCount by rememberSaveable { mutableStateOf<Int?>(null) }
    var unauthShowcasePlayerCount by rememberSaveable { mutableStateOf<Int?>(null) }
    var showAuthPrivacyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(auth) {
        auth.authStateFlow().collect { firebaseUser ->
            val isStartupCheck = isInitialAuthEmission
            isInitialAuthEmission = false
            if (firebaseUser == null) {
                verifiedUid = null
                startupState = StartupAuthState.Unauthenticated
            } else if (verifiedUid == firebaseUser.uid || !isStartupCheck) {
                verifiedUid = firebaseUser.uid
                unauthOfflinePlayerCount = null
                unauthShowcasePlayerCount = null
                startupAuthError = null
                startupState = StartupAuthState.Authenticated(firebaseUser)
            } else {
                val valid = verifyPersistedSession(auth, firebaseUser)
                if (valid || verifiedUid == firebaseUser.uid) {
                    verifiedUid = firebaseUser.uid
                    unauthOfflinePlayerCount = null
                    unauthShowcasePlayerCount = null
                    startupAuthError = null
                    startupState = StartupAuthState.Authenticated(firebaseUser)
                } else {
                    verifiedUid = null
                    startupAuthError = "Your saved Google session expired. Please sign in again."
                    startupState = StartupAuthState.Unauthenticated
                }
            }
        }
    }

    var showBrandingSplash by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        if (showBrandingSplash) {
            delay(1700L)
            showBrandingSplash = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val state = startupState) {
            is StartupAuthState.Checking -> {
                StartupAuthLoadingScreen()
            }
            is StartupAuthState.Unauthenticated -> {
                val offlineCount = unauthOfflinePlayerCount
                val showcaseCount = unauthShowcasePlayerCount
                when {
                    offlineCount != null -> {
                        OfflineGameTableScreen(
                            playerCount = offlineCount,
                            humanDisplayName = if (guestProfile.isGuestActive) guestProfile.displayName else "You",
                            humanAvatarIndex = if (guestProfile.isGuestActive) guestProfile.avatarIndex else 0,
                            onNavigateBack = { unauthOfflinePlayerCount = null }
                        )
                    }
                    showcaseCount != null -> {
                        GameTableShowcaseScreen(
                            initialPlayerCount = showcaseCount,
                            onNavigateBackToLobby = { unauthShowcasePlayerCount = null }
                        )
                    }
                    guestProfile.isGuestActive -> {
                        GuestLobbyScreen(
                            guestProfile = guestProfile,
                            enableSelfUpdate = enableSelfUpdate,
                            updateUiStateFlow = updateViewModel.uiState,
                            onUpdateGuestProfile = { newName, newAvatar ->
                                appScope.launch {
                                    guestProfileStore.updateGuestProfile(newName, newAvatar)
                                }
                            },
                            onPrepareGoogleUpgrade = {
                                guestProfileStore.prepareGoogleUpgrade()
                            },
                            onCancelPendingUpgrade = {
                                appScope.launch {
                                    guestProfileStore.cancelPendingGoogleUpgrade()
                                }
                            },
                            onGoogleUpgradeSuccess = { user ->
                                verifiedUid = user.uid
                                unauthOfflinePlayerCount = null
                                unauthShowcasePlayerCount = null
                                startupAuthError = null
                                startupState = StartupAuthState.Authenticated(user)
                            },
                            onOpenOfflineGame = { count -> unauthOfflinePlayerCount = count },
                            onOpenShowcase = { count -> unauthShowcasePlayerCount = count },
                            onCheckForUpdates = { updateViewModel.checkManually() },
                            onOpenAvailableUpdate = { updateViewModel.reopenAvailableUpdateDialog() },
                            onSaveUpdateSettings = { repo, manifestUrl ->
                                updateViewModel.saveUpdateSettings(repo, manifestUrl)
                            },
                            onExitGuestMode = {
                                appScope.launch {
                                    guestProfileStore.deactivateGuestSession()
                                }
                            },
                            auth = auth
                        )
                    }
                    else -> {
                        AuthScreen(
                            onAuthSuccess = { user ->
                                verifiedUid = user.uid
                                unauthOfflinePlayerCount = null
                                unauthShowcasePlayerCount = null
                                startupAuthError = null
                                startupState = StartupAuthState.Authenticated(user)
                            },
                            onContinueAsGuest = {
                                appScope.launch {
                                    guestProfileStore.activateGuestSession()
                                }
                            },
                            onPlayOffline = { count -> unauthOfflinePlayerCount = count },
                            onOpenPrivacyPolicy = { showAuthPrivacyDialog = true },
                            initialErrorMessage = startupAuthError,
                            auth = auth
                        )
                    }
                }
            }
            is StartupAuthState.Authenticated -> {
                val user = state.user
                val uid = user.uid
                val defaultName = user.displayName?.takeIf { it.isNotBlank() } ?: "Royal Player"
                key(uid) {
                    AuthenticatedNavHost(
                        currentUserId = uid,
                        defaultDisplayName = defaultName,
                        guestProfileStore = guestProfileStore,
                        enableSelfUpdate = enableSelfUpdate,
                        auth = auth,
                        updateUiStateFlow = updateViewModel.uiState,
                        onCheckForUpdates = { updateViewModel.checkManually() },
                        onOpenAvailableUpdate = { updateViewModel.reopenAvailableUpdateDialog() },
                        onSaveUpdateSettings = { repo, manifestUrl ->
                            updateViewModel.saveUpdateSettings(repo, manifestUrl)
                        }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showBrandingSplash,
            enter = EnterTransition.None,
            exit = fadeOut(animationSpec = tween(durationMillis = 450))
        ) {
            BrandingSplashScreen()
        }
    }

    if (showAuthPrivacyDialog && startupState is StartupAuthState.Unauthenticated) {
        PrivacyPolicyDialog(onDismiss = { showAuthPrivacyDialog = false })
    }

    if (enableSelfUpdate) {
        UpdateDialogsOverlay(
            updateViewModel = updateViewModel,
            visible = !showBrandingSplash,
            onOpenInstallPermissionSettings = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    )
                    installPermissionLauncher.launch(intent)
                } else {
                    updateViewModel.onPermissionSettingsReturned()
                }
            }
        )
    }
}

@Composable
private fun UpdateDialogsOverlay(
    updateViewModel: AppUpdateViewModel,
    visible: Boolean,
    onOpenInstallPermissionSettings: () -> Unit
) {
    if (!visible) return
    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()

    val availableManifest = updateUiState.availableManifest
    if (updateUiState.showUpdateDialog && availableManifest != null) {
        UpdateAvailableDialog(
            manifest = availableManifest,
            installedVersionName = updateUiState.installedVersion.versionName,
            onUpdateNow = { updateViewModel.startUpdateDownload() },
            onLater = { updateViewModel.dismissUpdateDialog() }
        )
    }

    if (updateUiState.isDownloading || updateUiState.isVerifying) {
        UpdateDownloadProgressDialog(
            uiState = updateUiState,
            onCancel = { updateViewModel.cancelDownload() }
        )
    }

    if (updateUiState.showPermissionExplanation) {
        InstallPermissionExplanationDialog(
            onOpenSettings = onOpenInstallPermissionSettings,
            onLater = { updateViewModel.dismissPermissionExplanation() }
        )
    }

    updateUiState.errorMessage?.let { errorMsg ->
        UpdateErrorDialog(
            message = errorMsg,
            onRetry = if (updateUiState.canRetryDownload && availableManifest != null) {
                { updateViewModel.retryUpdateDownload() }
            } else {
                null
            },
            onDismiss = { updateViewModel.clearErrorMessage() }
        )
    }
}

@Composable
private fun StartupAuthLoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("startup_auth_loading_screen"),
        contentAlignment = Alignment.Center
    ) {
        PalaceCardRoomBackground(dimmedForMenus = true)

        Column(
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldDeep,
                border = BorderStroke(1.5.dp, GoldRoyal),
                shadowElevation = 10.dp,
                modifier = Modifier.size(96.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_lobby_crest_1795791877837),
                    contentDescription = "Natish Card Game emblem",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                )
            }
            Text(
                text = "NATISH CARD GAME",
                style = MaterialTheme.typography.titleLarge,
                color = GoldChampagne
            )
            CircularProgressIndicator(
                color = GoldRoyal,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = "Restoring your session...",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSage
            )
        }
    }
}

@Composable
private fun AuthenticatedNavHost(
    currentUserId: String,
    defaultDisplayName: String,
    guestProfileStore: GuestProfileStore,
    enableSelfUpdate: Boolean,
    auth: FirebaseAuth = Firebase.auth,
    updateUiStateFlow: StateFlow<UpdateUiState>,
    onCheckForUpdates: () -> Unit,
    onOpenAvailableUpdate: () -> Unit,
    onSaveUpdateSettings: (String, String) -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        CredentialManager.create(context.findActivity() ?: context)
    }
    var offlineHumanName by rememberSaveable { mutableStateOf(defaultDisplayName) }
    var offlineHumanAvatar by rememberSaveable { mutableIntStateOf(0) }

    NavHost(
        navController = navController,
        startDestination = ROUTE_LOBBY,
        enterTransition = {
            fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing)) +
                slideInHorizontally(animationSpec = tween(260, easing = FastOutSlowInEasing)) { it / 14 }
        },
        exitTransition = {
            fadeOut(animationSpec = tween(200)) +
                slideOutHorizontally(animationSpec = tween(220)) { -it / 16 }
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                slideInHorizontally(animationSpec = tween(240, easing = FastOutSlowInEasing)) { -it / 14 }
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(200)) +
                slideOutHorizontally(animationSpec = tween(220)) { it / 14 }
        }
    ) {
        composable(ROUTE_LOBBY) {
            val lobbyViewModel: LobbyViewModel = viewModel(
                key = currentUserId,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        LobbyViewModel(
                            repository = CourtPieceRepository(db),
                            networkMonitor = NetworkMonitor(app),
                            currentUserId = currentUserId,
                            defaultDisplayName = defaultDisplayName,
                            guestProfileStore = guestProfileStore
                        )
                    }
                }
            )

            val hubViewModel: MultiplayerHubViewModel = viewModel(
                key = "hub_$currentUserId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        MultiplayerHubViewModel(
                            currentUserId = currentUserId,
                            quickMatchRepository = QuickMatchRepository(db),
                            socialRepository = SocialRepository(db),
                            rankingRepository = RankingRepository(db),
                            networkMonitor = NetworkMonitor(app)
                        )
                    }
                }
            )
            val adaptiveAiStore = remember(context) { AdaptiveAiStore(context) }

            LobbyScreen(
                viewModel = lobbyViewModel,
                fallbackUserName = defaultDisplayName,
                onOpenRoom = { roomId ->
                    navController.navigate("room/$roomId") {
                        launchSingleTop = true
                    }
                },
                onOpenOfflineGame = { playerCount, name, avatar ->
                    offlineHumanName = name
                    offlineHumanAvatar = avatar
                    navController.navigate("offline/$playerCount") {
                        launchSingleTop = true
                    }
                },
                onOpenShowcase = { playerCount ->
                    navController.navigate("table_showcase/$playerCount") {
                        launchSingleTop = true
                    }
                },
                onSignOut = {
                    signOutUser(credentialManager, scope, auth)
                },
                onDeleteAccount = { onDone ->
                    lobbyViewModel.deleteAccount(
                        context = context,
                        credentialManager = credentialManager,
                        auth = auth,
                        onDeleted = onDone
                    )
                },
                enableSelfUpdate = enableSelfUpdate,
                updateUiStateFlow = updateUiStateFlow,
                onCheckForUpdates = onCheckForUpdates,
                onOpenAvailableUpdate = onOpenAvailableUpdate,
                onSaveUpdateSettings = onSaveUpdateSettings,
                hubViewModel = hubViewModel,
                adaptiveAiStore = adaptiveAiStore
            )
        }

        composable(
            route = ROUTE_OFFLINE_GAME,
            arguments = listOf(navArgument("playerCount") { type = NavType.IntType })
        ) { backStackEntry ->
            val playerCount = backStackEntry.arguments?.getInt("playerCount") ?: 4
            OfflineGameTableScreen(
                playerCount = playerCount,
                humanDisplayName = offlineHumanName,
                humanAvatarIndex = offlineHumanAvatar,
                onNavigateBack = {
                    navController.popBackStack(ROUTE_LOBBY, inclusive = false)
                }
            )
        }

        composable(
            route = ROUTE_SHOWCASE,
            arguments = listOf(navArgument("playerCount") { type = NavType.IntType })
        ) { backStackEntry ->
            val playerCount = backStackEntry.arguments?.getInt("playerCount") ?: 4
            GameTableShowcaseScreen(
                initialPlayerCount = playerCount,
                onNavigateBackToLobby = {
                    navController.popBackStack(ROUTE_LOBBY, inclusive = false)
                }
            )
        }

        composable(
            route = ROUTE_ROOM,
            arguments = listOf(navArgument("roomId") { type = NavType.StringType })
        ) { backStackEntry ->
            val roomId = backStackEntry.arguments?.getString("roomId").orEmpty()
            val roomViewModel: RoomViewModel = viewModel(
                key = "${currentUserId}_$roomId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        RoomViewModel(
                            repository = CourtPieceRepository(db),
                            networkMonitor = NetworkMonitor(app),
                            voiceEngine = RoomVoiceEngine(app),
                            currentUserId = currentUserId,
                            roomId = roomId
                        )
                    }
                }
            )

            val roomState by roomViewModel.roomState.collectAsStateWithLifecycle()
            val room = (roomState as? UiState.Success)?.data

            when {
                roomState is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = GoldRoyal)
                    }
                }
                room?.status == "PLAYING" -> {
                    GameTableScreen(
                        viewModel = roomViewModel,
                        onNavigateBackToLobby = {
                            navController.popBackStack(ROUTE_LOBBY, inclusive = false)
                        }
                    )
                }
                room?.status == "FINISHED" -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("This table has been closed.", color = CreamText)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { navController.popBackStack(ROUTE_LOBBY, inclusive = false) }) {
                                Text("Return to Lobby")
                            }
                        }
                    }
                }
                else -> {
                    WaitingRoomScreen(
                        viewModel = roomViewModel,
                        onNavigateBackToLobby = {
                            navController.popBackStack(ROUTE_LOBBY, inclusive = false)
                        }
                    )
                }
            }
        }
    }
}
