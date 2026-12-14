package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.GameRoom
import com.example.data.model.UiState
import com.example.ui.components.PalaceCardRoomBackground
import com.example.ui.components.RoyalAvatarBadge
import com.google.firebase.Timestamp
import java.text.DateFormat
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldFelt
import com.example.ui.theme.EmeraldFeltBright
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusReconnecting
import com.example.ui.viewmodel.LobbyViewModel
import com.example.update.UpdateUiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Composable
fun LobbyScreen(
    viewModel: LobbyViewModel,
    fallbackUserName: String,
    onOpenRoom: (String) -> Unit,
    onOpenOfflineGame: (Int) -> Unit,
    onOpenShowcase: (Int) -> Unit,
    onSignOut: () -> Unit,
    updateUiStateFlow: StateFlow<UpdateUiState>? = null,
    onCheckForUpdates: () -> Unit = {},
    onOpenAvailableUpdate: () -> Unit = {},
    onSaveUpdateSettings: (String, String) -> Unit = { _, _ -> }
) {
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val activeRoomsState by viewModel.activeRoomsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isActionLoading by viewModel.isActionLoading.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val navigateToRoomId by viewModel.navigateToRoomId.collectAsStateWithLifecycle()
    val hasAvailableUpdate by remember(updateUiStateFlow) {
        updateUiStateFlow?.map { it.availableManifest != null }?.distinctUntilChanged() ?: flowOf(false)
    }.collectAsStateWithLifecycle(initialValue = false)

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(navigateToRoomId) {
        val target = navigateToRoomId
        if (!target.isNullOrBlank()) {
            viewModel.consumeNavigation()
            onOpenRoom(target)
        }
    }

    LaunchedEffect(errorMessage) {
        val msg = errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    val currentProfile = (profileState as? UiState.Success)?.data
    val playerName = currentProfile?.displayName?.ifBlank { fallbackUserName } ?: fallbackUserName
    val avatarIndex = currentProfile?.avatarIndex ?: 0

    var roomNameInput by rememberSaveable { mutableStateOf("Royal Emerald Table") }
    var selectedPlayerCount by rememberSaveable { mutableIntStateOf(4) }
    var joinCodeInput by rememberSaveable { mutableStateOf("") }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showRulebookDialog by remember { mutableStateOf(false) }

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
                // Compact Top Landscape Header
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
                                .testTag("edit_profile_row")
                        ) {
                            RoyalAvatarBadge(
                                avatarIndex = avatarIndex,
                                teamIndex = 0,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = playerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = GoldChampagne
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Edit profile",
                                        tint = MutedSage,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                                        contentDescription = if (isOnline) "Connected" else "Offline",
                                        tint = if (isOnline) StatusOnline else StatusReconnecting,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isOnline) "Connected to Lobby" else "Reconnecting...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOnline) StatusOnline else StatusReconnecting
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
                                text = "ROYAL COURT PIECE",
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
                                    .testTag("lobby_rules_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoStories,
                                    contentDescription = "Court Piece Rules Book",
                                    tint = GoldChampagne
                                )
                            }

                            if (updateUiStateFlow != null) {
                                IconButton(
                                    onClick = { showSettingsDialog = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("lobby_settings_button")
                                ) {
                                    Box {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = "App Settings and Updates",
                                            tint = GoldChampagne
                                        )
                                        if (hasAvailableUpdate) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(StatusOnline)
                                            )
                                        }
                                    }
                                }
                            }

                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = "Sign out",
                                    tint = GoldChampagne
                                )
                            }
                        }
                    }
                }

                // Active Rooms Reconnection Strip (horizontal scroll if multiple)
                val activeRooms = (activeRoomsState as? UiState.Success)?.data.orEmpty()
                if (activeRooms.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(activeRooms, key = { it.id }) { room ->
                            ActiveReconnectRoomCard(
                                room = room,
                                onReconnect = { onOpenRoom(room.id) }
                            )
                        }
                    }
                }

                // Two-Column Landscape Lobby Workspace
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Left Column: Create Private Table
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
                                    imageVector = Icons.Filled.AddCircle,
                                    contentDescription = "Create private room",
                                    tint = GoldChampagne
                                )
                                Column {
                                    Text(
                                        text = "Create Private Table",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = GoldChampagne
                                    )
                                    Text(
                                        text = "Anticlockwise • Alternating teams",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSage
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = roomNameInput,
                                onValueChange = { roomNameInput = it.take(40) },
                                label = { Text("Table Name") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldRoyal,
                                    unfocusedBorderColor = EmeraldBorder,
                                    focusedLabelColor = GoldChampagne,
                                    unfocusedLabelColor = MutedSage,
                                    focusedTextColor = CreamText,
                                    unfocusedTextColor = CreamText,
                                    cursorColor = GoldRoyal
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_room_name_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PlayerCountOptionCard(
                                    count = 4,
                                    subtitle = "2 vs 2",
                                    selected = selectedPlayerCount == 4,
                                    onClick = { selectedPlayerCount = 4 },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("select_4_players")
                                )
                                PlayerCountOptionCard(
                                    count = 6,
                                    subtitle = "3 vs 3",
                                    selected = selectedPlayerCount == 6,
                                    onClick = { selectedPlayerCount = 6 },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("select_6_players")
                                )
                            }

                            Button(
                                onClick = {
                                    viewModel.createRoom(
                                        roomName = roomNameInput,
                                        playerCount = selectedPlayerCount,
                                        hostName = playerName,
                                        hostAvatarIndex = avatarIndex
                                    )
                                },
                                enabled = !isActionLoading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldChampagne,
                                    contentColor = EmeraldAbyss
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("create_room_button")
                            ) {
                                Text(
                                    text = "Create ${selectedPlayerCount}-Player Room",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Right Column: Join Private Room + Rulebook Engine Status
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = EmeraldDeep.copy(alpha = 0.92f),
                            border = BorderStroke(1.4.dp, GoldRoyal.copy(alpha = 0.55f)),
                            shadowElevation = 8.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Login,
                                        contentDescription = "Join by code",
                                        tint = GoldChampagne
                                    )
                                    Column {
                                        Text(
                                            text = "Join Private Room",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = GoldChampagne
                                        )
                                        Text(
                                            text = "Enter a 6-character table invite code",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSage
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = joinCodeInput,
                                    onValueChange = { raw ->
                                        joinCodeInput = raw.uppercase()
                                            .filter { it.isLetterOrDigit() }
                                            .take(6)
                                    },
                                    label = { Text("Room Code (e.g. EMR429)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters
                                    ),
                                    textStyle = MaterialTheme.typography.titleLarge.copy(
                                        color = GoldChampagne,
                                        fontFamily = MaterialTheme.typography.labelMedium.fontFamily
                                    ),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = GoldRoyal,
                                        unfocusedBorderColor = EmeraldBorder,
                                        focusedLabelColor = GoldChampagne,
                                        unfocusedLabelColor = MutedSage,
                                        cursorColor = GoldRoyal
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("join_room_code_input")
                                )

                                Button(
                                    onClick = {
                                        viewModel.joinRoomByCode(joinCodeInput, playerName, avatarIndex)
                                    },
                                    enabled = !isActionLoading && joinCodeInput.length == 6,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldRoyal,
                                        contentColor = EmeraldAbyss
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("join_room_button")
                                ) {
                                    if (isActionLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = EmeraldAbyss,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text(
                                            text = "Join Table",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = EmeraldCardSurface.copy(alpha = 0.90f),
                            border = BorderStroke(1.2.dp, GoldRoyal.copy(alpha = 0.45f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Solo Offline Match (vs Computer AI)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GoldChampagne
                                )
                                Text(
                                    text = "Play full Court Piece locally with 5+3 dealing, auction, trump reveal, Joker, Naresh Court, mid-hand bidding, and dual penalty scoring.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSage
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onOpenOfflineGame(4) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = GoldRoyal,
                                            contentColor = EmeraldAbyss
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("play_offline_4p_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SmartToy,
                                            contentDescription = "Play 4-player offline",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Play 4P vs AI",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Button(
                                        onClick = { onOpenOfflineGame(6) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = GoldChampagne,
                                            contentColor = EmeraldAbyss
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("play_offline_6p_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SmartToy,
                                            contentDescription = "Play 6-player offline",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Play 6P vs AI",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onOpenShowcase(selectedPlayerCount) },
                                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.55f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = GoldChampagne
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("open_showcase_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Style,
                                        contentDescription = "Preview sample table UI",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Table UI Sandbox (4P / 6P)",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        EditProfileDialog(
            initialName = playerName,
            initialAvatarIndex = avatarIndex,
            firstSignInAt = currentProfile?.firstSignInAt,
            onDismiss = { showProfileDialog = false },
            onSave = { newName, newAvatar ->
                showProfileDialog = false
                viewModel.updateProfile(newName, newAvatar)
            }
        )
    }

    if (showSettingsDialog && updateUiStateFlow != null) {
        val settingsUpdateState by updateUiStateFlow.collectAsStateWithLifecycle()
        AppSettingsDialog(
            uiState = settingsUpdateState,
            onCheckForUpdates = onCheckForUpdates,
            onOpenAvailableUpdate = onOpenAvailableUpdate,
            onSaveUpdateSettings = onSaveUpdateSettings,
            onOpenRulesBook = { showRulebookDialog = true },
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showRulebookDialog) {
        RulebookReferenceDialog(onDismiss = { showRulebookDialog = false })
    }
}

@Composable
private fun PlayerCountOptionCard(
    count: Int,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) EmeraldFeltBright else EmeraldCardSurface.copy(alpha = 0.88f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) GoldHighlight else GoldRoyal.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Groups,
                contentDescription = "$count players",
                tint = if (selected) GoldChampagne else MutedSage,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = "$count Players",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) GoldChampagne else CreamText
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSage
                )
            }
        }
    }
}

@Composable
private fun ActiveReconnectRoomCard(
    room: GameRoom,
    onReconnect: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EmeraldCardSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, GoldHighlight),
        shadowElevation = 6.dp,
        modifier = Modifier
            .widthIn(min = 280.dp, max = 380.dp)
            .testTag("reconnect_room_card_${room.roomCode}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = room.roomName,
                        style = MaterialTheme.typography.titleSmall,
                        color = GoldChampagne,
                        maxLines = 1
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = EmeraldAbyss
                    ) {
                        Text(
                            text = room.roomCode,
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldRoyal,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${room.seats.size}/${room.playerCount} seated • ${room.status.lowercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CreamText
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            OutlinedButton(
                onClick = onReconnect,
                border = BorderStroke(1.dp, GoldChampagne),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("reconnect_button_${room.roomCode}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Reconnect",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Rejoin")
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    initialName: String,
    initialAvatarIndex: Int,
    firstSignInAt: Timestamp?,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedAvatar by remember { mutableIntStateOf(initialAvatarIndex) }
    val firstSignInFormatted = remember(firstSignInAt) {
        firstSignInAt?.toDate()?.let { date ->
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(date)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldDeep,
        titleContentColor = GoldHighlight,
        textContentColor = CreamText,
        title = { Text("Player Identity") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldRoyal,
                        unfocusedBorderColor = EmeraldBorder,
                        focusedLabelColor = GoldChampagne,
                        unfocusedLabelColor = MutedSage,
                        focusedTextColor = CreamText,
                        unfocusedTextColor = CreamText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (firstSignInFormatted != null) {
                    Text(
                        text = "First signed in: $firstSignInFormatted",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSage
                    )
                }
                Text(
                    text = "Royal Emblem",
                    style = MaterialTheme.typography.labelLarge,
                    color = CreamText
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items((0..11).toList()) { idx ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { selectedAvatar = idx }
                                .padding(2.dp)
                        ) {
                            RoyalAvatarBadge(
                                avatarIndex = idx,
                                teamIndex = if (selectedAvatar == idx) 0 else 1,
                                size = if (selectedAvatar == idx) 46.dp else 38.dp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, selectedAvatar) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldRoyal,
                    contentColor = EmeraldAbyss
                )
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedSage)
            }
        }
    )
}
