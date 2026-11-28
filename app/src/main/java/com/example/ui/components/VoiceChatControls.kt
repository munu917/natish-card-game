package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.data.model.RoomSeat
import com.example.data.model.VoiceStream
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldFelt
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusReconnecting
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBSilver

@Composable
fun VoiceChatControlPill(
    seats: List<RoomSeat>,
    currentUserId: String,
    voiceStreams: Map<String, VoiceStream>,
    micEnabled: Boolean,
    speakerMuted: Boolean,
    mutedPeerUids: Set<String>,
    localSpeaking: Boolean,
    localAudioLevel: Double,
    compact: Boolean = false,
    onToggleMic: (Boolean) -> Unit,
    onToggleSpeakerMute: () -> Unit,
    onTogglePeerMute: (String) -> Unit,
    onPermissionDenied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showRosterDialog by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleMic(true)
        } else {
            onPermissionDenied()
        }
    }

    val handleMicClick: () -> Unit = {
        if (micEnabled) {
            onToggleMic(false)
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onToggleMic(true)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val activeMicCount = seats.count { seat ->
        if (seat.uid == currentUserId) micEnabled else voiceStreams[seat.uid]?.micEnabled == true
    }
    val anyoneElseTalking = seats.any { seat ->
        seat.uid != currentUserId &&
            seat.uid !in mutedPeerUids &&
            voiceStreams[seat.uid]?.micEnabled == true &&
            voiceStreams[seat.uid]?.speaking == true
    }

    val micBorderColor by animateColorAsState(
        targetValue = when {
            micEnabled && localSpeaking -> StatusOnline
            micEnabled -> GoldChampagne
            else -> EmeraldBorder
        },
        label = "micBorderColor"
    )
    val micBgColor by animateColorAsState(
        targetValue = when {
            micEnabled && localSpeaking -> StatusOnline.copy(alpha = 0.22f)
            micEnabled -> GoldRoyal.copy(alpha = 0.16f)
            else -> EmeraldAbyss.copy(alpha = 0.72f)
        },
        label = "micBgColor"
    )

    if (compact) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = handleMicClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("voice_mic_toggle_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                micEnabled && localSpeaking -> StatusOnline.copy(alpha = 0.24f)
                                micEnabled -> GoldRoyal.copy(alpha = 0.2f)
                                else -> EmeraldDeep.copy(alpha = 0.55f)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            micEnabled && localSpeaking -> Icons.Filled.GraphicEq
                            micEnabled -> Icons.Filled.Mic
                            else -> Icons.Filled.MicOff
                        },
                        contentDescription = if (micEnabled) "Turn microphone off" else "Turn microphone on",
                        tint = when {
                            micEnabled && localSpeaking -> StatusOnline
                            micEnabled -> GoldChampagne
                            else -> MutedSage
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            IconButton(
                onClick = onToggleSpeakerMute,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("voice_speaker_toggle_button")
            ) {
                Icon(
                    imageVector = if (speakerMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (speakerMuted) "Unmute table audio" else "Mute table audio",
                    tint = if (speakerMuted) StatusOffline else GoldChampagne.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showRosterDialog = true }
                    .padding(horizontal = 6.dp)
                    .testTag("voice_roster_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.RecordVoiceOver,
                    contentDescription = "Open table voice roster",
                    tint = if (anyoneElseTalking) StatusOnline else MutedSage,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "$activeMicCount/${seats.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (anyoneElseTalking) StatusOnline else MutedSage,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = EmeraldCardSurface,
            border = BorderStroke(
                width = 1.dp,
                color = if (micEnabled || anyoneElseTalking) GoldRoyal.copy(alpha = 0.75f) else EmeraldBorder
            ),
            modifier = modifier
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Mic On/Off Button
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = micBgColor,
                    border = BorderStroke(1.dp, micBorderColor),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = handleMicClick)
                        .testTag("voice_mic_toggle_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                micEnabled && localSpeaking -> Icons.Filled.GraphicEq
                                micEnabled -> Icons.Filled.Mic
                                else -> Icons.Filled.MicOff
                            },
                            contentDescription = if (micEnabled) "Turn microphone off" else "Turn microphone on",
                            tint = when {
                                micEnabled && localSpeaking -> StatusOnline
                                micEnabled -> GoldChampagne
                                else -> MutedSage
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                micEnabled && localSpeaking -> "Talking"
                                micEnabled -> "Mic On"
                                else -> "Mic Off"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (micEnabled) CreamText else MutedSage,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Speaker Mute/Unmute Button
                IconButton(
                    onClick = onToggleSpeakerMute,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_speaker_toggle_button")
                ) {
                    Icon(
                        imageVector = if (speakerMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (speakerMuted) "Unmute table audio" else "Mute table audio",
                        tint = if (speakerMuted) StatusOffline else GoldChampagne,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Active Voice Roster Button
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (anyoneElseTalking) StatusOnline.copy(alpha = 0.16f) else EmeraldFelt.copy(alpha = 0.8f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (anyoneElseTalking) StatusOnline else GoldRoyal.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showRosterDialog = true }
                        .testTag("voice_roster_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RecordVoiceOver,
                            contentDescription = "Open table voice roster",
                            tint = if (anyoneElseTalking) StatusOnline else GoldChampagne,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "$activeMicCount/${seats.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldChampagne,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showRosterDialog) {
        VoiceRosterDialog(
            seats = seats,
            currentUserId = currentUserId,
            voiceStreams = voiceStreams,
            localMicEnabled = micEnabled,
            localSpeaking = localSpeaking,
            localAudioLevel = localAudioLevel,
            speakerMuted = speakerMuted,
            mutedPeerUids = mutedPeerUids,
            onToggleLocalMic = handleMicClick,
            onToggleSpeakerMute = onToggleSpeakerMute,
            onTogglePeerMute = onTogglePeerMute,
            onDismiss = { showRosterDialog = false }
        )
    }
}

@Composable
fun SeatVoiceIndicator(
    micEnabled: Boolean,
    speaking: Boolean,
    isLocallyMuted: Boolean,
    modifier: Modifier = Modifier
) {
    if (!micEnabled && !isLocallyMuted) return

    val pulseScale = if (micEnabled && speaking && !isLocallyMuted) {
        val transition = rememberInfiniteTransition(label = "seatVoicePulse")
        val scale by transition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(420, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "seatVoiceScale"
        )
        scale
    } else {
        1f
    }

    Surface(
        shape = CircleShape,
        color = when {
            isLocallyMuted -> StatusOffline.copy(alpha = 0.22f)
            speaking -> StatusOnline.copy(alpha = 0.25f)
            else -> GoldRoyal.copy(alpha = 0.18f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isLocallyMuted -> StatusOffline
                speaking -> StatusOnline
                else -> GoldChampagne.copy(alpha = 0.7f)
            }
        ),
        modifier = modifier
            .size(19.dp)
            .scale(pulseScale)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = when {
                    isLocallyMuted -> Icons.AutoMirrored.Filled.VolumeOff
                    speaking -> Icons.Filled.GraphicEq
                    else -> Icons.Filled.Mic
                },
                contentDescription = when {
                    isLocallyMuted -> "Muted player"
                    speaking -> "Player speaking"
                    else -> "Microphone on"
                },
                tint = when {
                    isLocallyMuted -> StatusOffline
                    speaking -> StatusOnline
                    else -> GoldChampagne
                },
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
private fun VoiceRosterDialog(
    seats: List<RoomSeat>,
    currentUserId: String,
    voiceStreams: Map<String, VoiceStream>,
    localMicEnabled: Boolean,
    localSpeaking: Boolean,
    localAudioLevel: Double,
    speakerMuted: Boolean,
    mutedPeerUids: Set<String>,
    onToggleLocalMic: () -> Unit,
    onToggleSpeakerMute: () -> Unit,
    onTogglePeerMute: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EmeraldCardSurface,
            border = BorderStroke(1.5.dp, GoldRoyal),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "TABLE VOICE CHAT",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldChampagne,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "All seated players can turn on their mic and talk together",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSage
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_voice_roster_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close voice chat panel",
                            tint = GoldChampagne
                        )
                    }
                }

                // Master Table Speaker Mute Row
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldAbyss.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, EmeraldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (speakerMuted) "Table speaker is muted" else "Table speaker is active",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (speakerMuted) StatusOffline else CreamText
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (speakerMuted) StatusOffline.copy(alpha = 0.2f) else EmeraldFelt,
                            border = BorderStroke(1.dp, if (speakerMuted) StatusOffline else GoldRoyal),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onToggleSpeakerMute)
                                .testTag("roster_speaker_mute_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (speakerMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (speakerMuted) "Unmute speaker" else "Mute speaker",
                                    tint = if (speakerMuted) StatusOffline else GoldChampagne,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (speakerMuted) "Unmute Speaker" else "Mute Speaker",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CreamText,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Player List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 210.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    seats.sortedBy { it.seatIndex }.forEach { seat ->
                        val isSelf = seat.uid == currentUserId
                        val stream = voiceStreams[seat.uid]
                        val micOn = if (isSelf) localMicEnabled else (stream?.micEnabled == true)
                        val speaking = if (isSelf) localSpeaking else (stream?.speaking == true)
                        val level = if (isSelf) localAudioLevel else (stream?.audioLevel ?: 0.0)
                        val isPeerMuted = !isSelf && seat.uid in mutedPeerUids
                        val teamColor = if (seat.teamIndex == 0) TeamAGold else TeamBSilver

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldAbyss.copy(alpha = 0.78f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = when {
                                    isPeerMuted -> StatusOffline.copy(alpha = 0.6f)
                                    micOn && speaking -> StatusOnline
                                    micOn -> GoldRoyal.copy(alpha = 0.6f)
                                    else -> EmeraldBorder
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    RoyalAvatarBadge(
                                        avatarIndex = seat.avatarIndex,
                                        teamIndex = seat.teamIndex,
                                        size = 28.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (isSelf) "${seat.displayName} (You)" else seat.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = CreamText,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = teamColor.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = if (seat.teamIndex == 0) "Team A" else "Team B",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = teamColor,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = when {
                                                isPeerMuted -> "Muted by you"
                                                micOn && speaking -> "Speaking now"
                                                micOn -> "Mic open"
                                                else -> "Mic muted"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                isPeerMuted -> StatusOffline
                                                micOn && speaking -> StatusOnline
                                                micOn -> GoldChampagne
                                                else -> MutedSage
                                            }
                                        )
                                        if (micOn && !isPeerMuted) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            LinearProgressIndicator(
                                                progress = { level.toFloat().coerceIn(0.05f, 1f) },
                                                color = if (speaking) StatusOnline else GoldRoyal.copy(alpha = 0.5f),
                                                trackColor = EmeraldFelt,
                                                modifier = Modifier
                                                    .fillMaxWidth(0.75f)
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                if (isSelf) {
                                    IconButton(
                                        onClick = onToggleLocalMic,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("roster_self_mic_button")
                                    ) {
                                        Icon(
                                            imageVector = if (localMicEnabled) Icons.Filled.Mic else Icons.Filled.MicOff,
                                            contentDescription = if (localMicEnabled) "Mute my microphone" else "Unmute my microphone",
                                            tint = if (localMicEnabled) StatusOnline else StatusReconnecting
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = { onTogglePeerMute(seat.uid) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("roster_mute_peer_${seat.seatIndex}")
                                    ) {
                                        Icon(
                                            imageVector = if (isPeerMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = if (isPeerMuted) "Unmute ${seat.displayName}" else "Mute ${seat.displayName}",
                                            tint = if (isPeerMuted) StatusOffline else GoldChampagne
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
