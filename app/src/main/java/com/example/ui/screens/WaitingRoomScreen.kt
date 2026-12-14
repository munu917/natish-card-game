package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.GameRoom
import com.example.data.model.RoomSeat
import com.example.data.model.UiState
import com.example.data.model.VoiceStream
import com.example.ui.components.LuxuryOvalCardTable
import com.example.ui.components.PalaceCardRoomBackground
import com.example.ui.components.RoyalAvatarBadge
import com.example.ui.components.SeatVoiceIndicator
import com.example.ui.components.VoiceChatControlPill
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusReconnecting
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBSilver
import com.example.ui.viewmodel.RoomViewModel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun WaitingRoomScreen(
    viewModel: RoomViewModel,
    onNavigateBackToLobby: () -> Unit
) {
    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isActionLoading by viewModel.isActionLoading.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val didLeaveRoom by viewModel.didLeaveRoom.collectAsStateWithLifecycle()
    val voiceStreams by viewModel.voiceStreams.collectAsStateWithLifecycle()
    val micEnabled by viewModel.micEnabled.collectAsStateWithLifecycle()
    val speakerMuted by viewModel.speakerMuted.collectAsStateWithLifecycle()
    val mutedPeerUids by viewModel.mutedPeerUids.collectAsStateWithLifecycle()
    val localSpeaking by viewModel.localSpeaking.collectAsStateWithLifecycle()
    val localAudioLevel by viewModel.localAudioLevel.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val exitWaitingRoom: () -> Unit = {
        viewModel.stopMicrophone(publishState = true)
        onNavigateBackToLobby()
    }

    BackHandler {
        exitWaitingRoom()
    }

    LaunchedEffect(didLeaveRoom) {
        if (didLeaveRoom) onNavigateBackToLobby()
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    Scaffold(
        containerColor = EmeraldAbyss,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            PalaceCardRoomBackground(dimmedForMenus = true)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
            when (val state = roomState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(color = GoldRoyal)
                }
                is UiState.Error -> {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.message,
                            color = StatusOffline,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = onNavigateBackToLobby) {
                            Text("Return to Lobby")
                        }
                    }
                }
                is UiState.Success -> {
                    val room = state.data
                    if (room == null) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "This room has been closed by the host.",
                                color = CreamText,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = onNavigateBackToLobby) {
                                Text("Back to Lobby")
                            }
                        }
                    } else {
                        WaitingRoomLandscapeContent(
                            room = room,
                            currentUserId = viewModel.currentUserId,
                            isOnline = isOnline,
                            isActionLoading = isActionLoading,
                            voiceStreams = voiceStreams,
                            micEnabled = micEnabled,
                            speakerMuted = speakerMuted,
                            mutedPeerUids = mutedPeerUids,
                            localSpeaking = localSpeaking,
                            localAudioLevel = localAudioLevel,
                            onBackToLobby = exitWaitingRoom,
                            onCopyCode = { code ->
                                val clipboard =
                                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Room Code", code))
                                scope.launch {
                                    snackbarHostState.showSnackbar("Copied room code $code")
                                }
                            },
                            onShareCode = { code ->
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join my ${room.playerCount}-player Court Piece table! Room Code: $code"
                                    )
                                }
                                context.startActivity(
                                    Intent.createChooser(sendIntent, "Invite Players")
                                )
                            },
                            onSwapSeat = { viewModel.swapSeat(it) },
                            onToggleReady = { viewModel.toggleReady() },
                            onOpenTable = { viewModel.startOnlineMatch(room.roomCode) },
                            onLeaveRoom = { viewModel.leaveRoom() },
                            onToggleMic = { viewModel.setMicEnabled(it) },
                            onToggleSpeakerMute = { viewModel.toggleSpeakerMuted() },
                            onTogglePeerMute = { viewModel.togglePeerMuted(it) },
                            onVoicePermissionDenied = { viewModel.onVoicePermissionDenied() }
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun WaitingRoomLandscapeContent(
    room: GameRoom,
    currentUserId: String,
    isOnline: Boolean,
    isActionLoading: Boolean,
    voiceStreams: Map<String, VoiceStream>,
    micEnabled: Boolean,
    speakerMuted: Boolean,
    mutedPeerUids: Set<String>,
    localSpeaking: Boolean,
    localAudioLevel: Double,
    onBackToLobby: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: (String) -> Unit,
    onSwapSeat: (Int) -> Unit,
    onToggleReady: () -> Unit,
    onOpenTable: () -> Unit,
    onLeaveRoom: () -> Unit,
    onToggleMic: (Boolean) -> Unit,
    onToggleSpeakerMute: () -> Unit,
    onTogglePeerMute: (String) -> Unit,
    onVoicePermissionDenied: () -> Unit
) {
    val mySeat = room.seats.firstOrNull { it.uid == currentUserId }
    val isHost = room.hostUid == currentUserId

    Row(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 1040.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Left Control Rail: Room Info, Invite Code, Team Legend & Actions
        Column(
            modifier = Modifier
                .weight(0.38f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onBackToLobby,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("waiting_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to lobby",
                            tint = GoldChampagne
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = room.roomName,
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldChampagne,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                                contentDescription = "Connection status",
                                tint = if (isOnline) StatusOnline else StatusReconnecting,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isOnline) "${room.seats.size}/${room.playerCount} Seated • Anticlockwise" else "Reconnecting...",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOnline) MutedSage else StatusReconnecting
                            )
                        }
                    }
                }

                // Private Room Code Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldDeep.copy(alpha = 0.92f),
                    border = BorderStroke(1.2.dp, GoldRoyal.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "ROOM CODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage
                            )
                            Text(
                                text = room.roomCode,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = MaterialTheme.typography.labelMedium.fontFamily
                                ),
                                color = GoldChampagne,
                                modifier = Modifier.testTag("room_code_text")
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { onCopyCode(room.roomCode) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("copy_room_code_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy room code",
                                    tint = GoldChampagne
                                )
                            }
                            IconButton(
                                onClick = { onShareCode(room.roomCode) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("share_room_code_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = "Share room code",
                                    tint = GoldChampagne
                                )
                            }
                        }
                    }
                }

                // Voice Chat Controls (All Players Can Talk Together)
                VoiceChatControlPill(
                    seats = room.seats,
                    currentUserId = currentUserId,
                    voiceStreams = voiceStreams,
                    micEnabled = micEnabled,
                    speakerMuted = speakerMuted,
                    mutedPeerUids = mutedPeerUids,
                    localSpeaking = localSpeaking,
                    localAudioLevel = localAudioLevel,
                    compact = false,
                    onToggleMic = onToggleMic,
                    onToggleSpeakerMute = onToggleSpeakerMute,
                    onTogglePeerMute = onTogglePeerMute,
                    onPermissionDenied = onVoicePermissionDenied,
                    modifier = Modifier.fillMaxWidth()
                )

                // Team Legend
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldDeep.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TeamLegendPill(label = "Team A (Gold)", color = TeamAGold)
                            TeamLegendPill(label = "Team B (Silver)", color = TeamBSilver)
                        }
                        Text(
                            text = "Tap any empty seat on the table to switch seats.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSage
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Bottom Action Controls
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isHost) {
                    val isTableFull = room.seats.size == room.playerCount
                    Button(
                        onClick = onOpenTable,
                        enabled = !isActionLoading && isTableFull,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldRoyal,
                            contentColor = EmeraldAbyss
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_table_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Start match and deal cards",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isTableFull) "Start Match & Deal 5 Cards" else "Need ${room.playerCount - room.seats.size} More Player(s)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onLeaveRoom,
                        enabled = !isActionLoading,
                        border = BorderStroke(1.dp, EmeraldBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CreamText),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("leave_room_button")
                    ) {
                        Text("Leave")
                    }

                    OutlinedButton(
                        onClick = onToggleReady,
                        enabled = !isActionLoading && mySeat != null,
                        border = BorderStroke(1.dp, if (mySeat?.ready == true) StatusOnline else GoldRoyal),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (mySeat?.ready == true) StatusOnline else GoldChampagne
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("toggle_ready_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Ready toggle",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (mySeat?.ready == true) "Ready ✓" else "Ready")
                    }
                }
            }
        }

        // Right Arena: Wide Landscape 4P/6P Anticlockwise Seat Ring
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = EmeraldDeep.copy(alpha = 0.60f),
            border = BorderStroke(1.5.dp, GoldRoyal.copy(alpha = 0.55f)),
            modifier = Modifier
                .weight(0.62f)
                .fillMaxHeight()
        ) {
            LandscapeAnticlockwiseSeatRing(
                room = room,
                currentUserId = currentUserId,
                voiceStreams = voiceStreams,
                localMicEnabled = micEnabled,
                localSpeaking = localSpeaking,
                mutedPeerUids = mutedPeerUids,
                onTapEmptySeat = onSwapSeat
            )
        }
    }
}

@Composable
private fun LandscapeAnticlockwiseSeatRing(
    room: GameRoom,
    currentUserId: String,
    voiceStreams: Map<String, VoiceStream>,
    localMicEnabled: Boolean,
    localSpeaking: Boolean,
    mutedPeerUids: Set<String>,
    onTapEmptySeat: (Int) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
    ) {
        LuxuryOvalCardTable(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            showAnticlockwiseRing = false,
            showCenterWatermark = false
        )
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val centerX = wPx / 2f
        val centerY = hPx / 2f
        val radiusX = wPx * 0.36f
        val radiusY = hPx * 0.35f

        Canvas(modifier = Modifier.fillMaxSize()) {
            val ringRadius = minOf(size.width, size.height) * 0.24f
            drawCircle(
                color = GoldRoyal.copy(alpha = 0.28f),
                radius = ringRadius,
                style = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                )
            )
            val arrowTip = Offset(center.x + ringRadius, center.y - 7.dp.toPx())
            val path = Path().apply {
                moveTo(arrowTip.x, arrowTip.y)
                lineTo(arrowTip.x - 5.dp.toPx(), arrowTip.y + 9.dp.toPx())
                lineTo(arrowTip.x + 5.dp.toPx(), arrowTip.y + 9.dp.toPx())
                close()
            }
            drawPath(path, color = GoldRoyal.copy(alpha = 0.55f))
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.RotateLeft,
                contentDescription = "Anticlockwise gameplay",
                tint = GoldChampagne,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "${room.playerCount}P TABLE",
                style = MaterialTheme.typography.labelMedium,
                color = GoldChampagne
            )
            Text(
                text = "Anticlockwise",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSage
            )
        }

        val mySeatIndex = room.seats.firstOrNull { it.uid == currentUserId }?.seatIndex ?: 0

        for (seatIdx in 0 until room.playerCount) {
            val relativeStep = (seatIdx - mySeatIndex + room.playerCount) % room.playerCount
            val angleRad = (PI / 2.0) - (2.0 * PI * relativeStep / room.playerCount)
            val seatCenterX = centerX + (radiusX * cos(angleRad)).toFloat()
            val seatCenterY = centerY + (radiusY * sin(angleRad)).toFloat()

            val seat = room.seats.firstOrNull { it.seatIndex == seatIdx }
            val podWidthDp = 112.dp
            val podHeightDp = 64.dp

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (seatCenterX - (podWidthDp.toPx() / 2f)).roundToInt(),
                            y = (seatCenterY - (podHeightDp.toPx() / 2f)).roundToInt()
                        )
                    }
                    .size(width = podWidthDp, height = podHeightDp),
                contentAlignment = Alignment.Center
            ) {
                val seatUid = seat?.uid
                val isYou = seatUid == currentUserId
                val stream = seatUid?.let { voiceStreams[it] }
                val seatMicEnabled = if (isYou) localMicEnabled else (stream?.micEnabled == true)
                val seatSpeaking = if (isYou) localSpeaking else (stream?.speaking == true)
                val seatLocallyMuted = !isYou && seatUid != null && seatUid in mutedPeerUids

                SeatSlotCard(
                    seatIndex = seatIdx,
                    seat = seat,
                    connectionState = seat?.let { room.connectionStates[it.uid] } ?: "OFFLINE",
                    isYou = isYou,
                    micEnabled = seatMicEnabled,
                    speaking = seatSpeaking,
                    isLocallyMuted = seatLocallyMuted,
                    onClickEmpty = { onTapEmptySeat(seatIdx) }
                )
            }
        }
    }
}

@Composable
private fun SeatSlotCard(
    seatIndex: Int,
    seat: RoomSeat?,
    connectionState: String,
    isYou: Boolean,
    micEnabled: Boolean,
    speaking: Boolean,
    isLocallyMuted: Boolean,
    onClickEmpty: () -> Unit
) {
    val teamColor = if (seatIndex % 2 == 0) TeamAGold else TeamBSilver
    val teamLabel = if (seatIndex % 2 == 0) "Team A" else "Team B"

    if (seat == null) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EmeraldDeep.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, teamColor.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClickEmpty)
                .testTag("empty_seat_$seatIndex")
        ) {
            Column(
                modifier = Modifier.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Seat ${seatIndex + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = teamColor
                )
                Text(
                    text = "$teamLabel • Open",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSage
                )
            }
        }
    } else {
        val online = connectionState == "ONLINE"
        val isTalkingHighlight = micEnabled && speaking && !isLocallyMuted
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EmeraldCardSurface.copy(alpha = 0.95f),
            border = BorderStroke(
                width = when {
                    isTalkingHighlight -> 2.dp
                    isYou -> 2.dp
                    else -> 1.2.dp
                },
                color = if (isTalkingHighlight) StatusOnline else if (isYou) GoldHighlight else teamColor
            ),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    RoyalAvatarBadge(
                        avatarIndex = seat.avatarIndex,
                        teamIndex = seat.teamIndex,
                        size = 24.dp
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (online) StatusOnline else StatusReconnecting)
                    )
                    if (seat.ready) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Ready",
                            tint = StatusOnline,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    SeatVoiceIndicator(
                        micEnabled = micEnabled,
                        speaking = speaking,
                        isLocallyMuted = isLocallyMuted
                    )
                }
                Text(
                    text = if (isYou) "${seat.displayName} (You)" else seat.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = CreamText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$teamLabel • #${seatIndex + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = teamColor
                )
            }
        }
    }
}

@Composable
private fun TeamLegendPill(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = CreamText
        )
    }
}
