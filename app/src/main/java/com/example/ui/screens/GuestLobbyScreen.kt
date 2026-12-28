package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.auth.GuestProfile
import com.example.data.auth.findActivity
import com.example.data.auth.onGoogleSignInClicked
import com.example.ui.components.PalaceCardRoomBackground
import com.example.ui.components.RoyalAvatarBadge
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage
import com.example.update.UpdateUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
fun GuestLobbyScreen(
    guestProfile: GuestProfile,
    enableSelfUpdate: Boolean,
    updateUiStateFlow: StateFlow<UpdateUiState>?,
    onUpdateGuestProfile: (String, Int) -> Unit,
    onPrepareGoogleUpgrade: suspend () -> Unit,
    onCancelPendingUpgrade: () -> Unit,
    onGoogleUpgradeSuccess: (FirebaseUser) -> Unit,
    onOpenOfflineGame: (Int) -> Unit,
    onOpenShowcase: (Int) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenAvailableUpdate: () -> Unit,
    onSaveUpdateSettings: (String, String) -> Unit,
    onExitGuestMode: () -> Unit,
    auth: FirebaseAuth = Firebase.auth
) {
    val context = LocalContext.current
    val lifecycleScope = LocalLifecycleOwner.current.lifecycleScope
    val credentialManager = remember(context) {
        CredentialManager.create(context.findActivity() ?: context)
    }

    var isSigningIn by remember { mutableStateOf(false) }
    var statusError by remember { mutableStateOf<String?>(null) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showRulebookDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusError) {
        val msg = statusError
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            statusError = null
        }
    }

    BackHandler {
        onExitGuestMode()
    }

    val startGoogleUpgrade: () -> Unit = {
        if (!isSigningIn) {
            isSigningIn = true
            statusError = null
            lifecycleScope.launch {
                onPrepareGoogleUpgrade()
                onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = { user ->
                        isSigningIn = false
                        onGoogleUpgradeSuccess(user)
                    },
                    onAuthError = { msg ->
                        isSigningIn = false
                        onCancelPendingUpgrade()
                        statusError = msg
                    },
                    scope = lifecycleScope,
                    auth = auth,
                    onAuthCancelled = { msg ->
                        isSigningIn = false
                        onCancelPendingUpgrade()
                        statusError = msg
                    }
                )
            }
        }
    }

    Scaffold(
        containerColor = EmeraldAbyss,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            PalaceCardRoomBackground(dimmedForMenus = true)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .widthIn(max = 1020.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldDeep.copy(alpha = 0.92f),
                    border = BorderStroke(1.4.dp, GoldRoyal.copy(alpha = 0.65f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showProfileDialog = true }
                                .padding(4.dp)
                                .testTag("guest_edit_profile_row")
                        ) {
                            RoyalAvatarBadge(
                                avatarIndex = guestProfile.avatarIndex,
                                teamIndex = 0,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = guestProfile.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = GoldChampagne
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Edit guest profile",
                                        tint = MutedSage,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PersonOutline,
                                        contentDescription = "Guest Mode",
                                        tint = GoldRoyal,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Guest Mode (Offline Only)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldRoyal
                                    )
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "NATISH",
                                style = MaterialTheme.typography.headlineSmall,
                                color = GoldHighlight,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "OFFLINE GUEST LOUNGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldChampagne
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = { showRulebookDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("guest_rules_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoStories,
                                    contentDescription = "Court Piece Rules Book",
                                    tint = GoldChampagne
                                )
                            }

                            IconButton(
                                onClick = { showPrivacyDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("guest_privacy_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PrivacyTip,
                                    contentDescription = "Privacy Policy",
                                    tint = GoldChampagne
                                )
                            }

                            if (updateUiStateFlow != null) {
                                IconButton(
                                    onClick = { showSettingsDialog = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("guest_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = "App Settings",
                                        tint = GoldChampagne
                                    )
                                }
                            }

                            IconButton(
                                onClick = onExitGuestMode,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("exit_guest_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = "Return to Sign-In screen",
                                    tint = GoldChampagne
                                )
                            }
                        }
                    }
                }

                // Two-column Guest Lobby Workspace
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Left Column: Offline Matches vs AI + Table Sandbox
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = EmeraldDeep.copy(alpha = 0.92f),
                        border = BorderStroke(1.4.dp, GoldRoyal.copy(alpha = 0.6f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SmartToy,
                                    contentDescription = "Offline matches vs AI",
                                    tint = GoldChampagne
                                )
                                Column {
                                    Text(
                                        text = "Play Offline vs AI",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = GoldChampagne
                                    )
                                    Text(
                                        text = "Full 4P & 6P Natish Court Piece rules locally",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSage
                                    )
                                }
                            }

                            Text(
                                text = "Your guest name (${guestProfile.displayName}) and royal emblem appear at the table and stay saved on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CreamText
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onOpenOfflineGame(4) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldRoyal,
                                        contentColor = EmeraldAbyss
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("guest_play_offline_4p_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SmartToy,
                                        contentDescription = "Play 4-player offline",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play 4P vs AI", fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { onOpenOfflineGame(6) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldChampagne,
                                        contentColor = EmeraldAbyss
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("guest_play_offline_6p_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SmartToy,
                                        contentDescription = "Play 6-player offline",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play 6P vs AI", fontWeight = FontWeight.Bold)
                                }
                            }

                            OutlinedButton(
                                onClick = { showProfileDialog = true },
                                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("guest_customize_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit guest name and emblem",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Edit Guest Name & Emblem")
                            }

                            OutlinedButton(
                                onClick = { onOpenShowcase(4) },
                                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("guest_open_showcase_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Style,
                                    contentDescription = "Table UI Sandbox",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Table UI Sandbox (4P / 6P)")
                            }
                        }
                    }

                    // Right Column: Upgrade to Google Account for Online Rooms & Voice Chat
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = EmeraldCardSurface.copy(alpha = 0.92f),
                        border = BorderStroke(1.4.dp, GoldRoyal.copy(alpha = 0.55f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Google Sign-In required for online features",
                                    tint = GoldChampagne
                                )
                                Column {
                                    Text(
                                        text = "Online Rooms & Voice Chat",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = GoldChampagne
                                    )
                                    Text(
                                        text = "Requires Google Sign-In",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSage
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = EmeraldDeep.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(11.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "• Create & join private 4P / 6P multiplayer tables with 6-character codes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CreamText
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.MicOff,
                                            contentDescription = null,
                                            tint = MutedSage,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Live room voice chat is disabled in Guest Mode.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedSage
                                        )
                                    }
                                    Text(
                                        text = "• Upgrading preserves your custom Guest Name & Emblem onto your Google profile.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GoldChampagne
                                    )
                                }
                            }

                            Button(
                                onClick = startGoogleUpgrade,
                                enabled = !isSigningIn,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldRoyal,
                                    contentColor = EmeraldAbyss
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("guest_upgrade_google_button")
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(
                                        color = EmeraldAbyss,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Signing in...", fontWeight = FontWeight.Bold)
                                } else {
                                    Text(
                                        text = "Sign in with Google to Unlock Online",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { showPrivacyDialog = true },
                                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("guest_privacy_card_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PrivacyTip,
                                    contentDescription = "Privacy Policy",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Privacy Policy & Data Safety")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        EditProfileDialog(
            initialName = guestProfile.displayName,
            initialAvatarIndex = guestProfile.avatarIndex,
            firstSignInAt = null,
            onDismiss = { showProfileDialog = false },
            onSave = { newName, newAvatar ->
                showProfileDialog = false
                onUpdateGuestProfile(newName, newAvatar)
            }
        )
    }

    if (showSettingsDialog && updateUiStateFlow != null) {
        val settingsUpdateState by updateUiStateFlow.collectAsStateWithLifecycle()
        AppSettingsDialog(
            uiState = settingsUpdateState,
            enableSelfUpdate = enableSelfUpdate,
            onCheckForUpdates = onCheckForUpdates,
            onOpenAvailableUpdate = onOpenAvailableUpdate,
            onSaveUpdateSettings = onSaveUpdateSettings,
            onOpenRulesBook = { showRulebookDialog = true },
            onOpenPrivacyPolicy = { showPrivacyDialog = true },
            onDeleteAccount = null,
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }

    if (showRulebookDialog) {
        RulebookReferenceDialog(onDismiss = { showRulebookDialog = false })
    }
}
