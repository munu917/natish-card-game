package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.audio.AudioSettings
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.CardSuit
import com.example.data.model.RoomSeat
import com.example.game.BidLevel
import com.example.game.CourtPieceEngine
import com.example.game.CourtPieceGameState
import com.example.game.GamePhase
import com.example.game.HandOutcome
import com.example.game.TrumpOption
import com.example.ui.components.RoyalAvatarBadge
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
import com.example.ui.theme.SuitCrimson
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBSilver

@Composable
fun AuctionFloatingBar(
    gameState: CourtPieceGameState,
    isMyTurn: Boolean,
    isActionLoading: Boolean,
    onSubmitBid: (BidLevel?) -> Unit,
    modifier: Modifier = Modifier
) {
    val validBids = CourtPieceEngine.validNormalBids(gameState)
    val highestText = gameState.highestBid?.let { bid ->
        val bidderName = gameState.highestBidderSeatIndex
            ?.let { idx -> gameState.seats.firstOrNull { it.seatIndex == idx }?.displayName }
            ?: ""
        "High: ${bid.label} ($bidderName)"
    } ?: "Opening Bid"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = EmeraldAbyss.copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, if (isMyTurn) GoldChampagne else GoldRoyal.copy(alpha = 0.45f)),
        shadowElevation = 10.dp,
        modifier = modifier
            .widthIn(max = 520.dp)
            .testTag("auction_floating_bar")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Gavel,
                    contentDescription = "Normal auction",
                    tint = GoldRoyal,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isMyTurn) "YOUR AUCTION TURN • $highestText" else highestText,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isMyTurn) GoldChampagne else CreamText,
                    fontWeight = FontWeight.Bold
                )
            }

            if (isMyTurn) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BidLevel.entries.forEach { level ->
                        val enabled = level in validBids && !isActionLoading
                        Button(
                            onClick = { onSubmitBid(level) },
                            enabled = enabled,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (level == BidLevel.COURT) GoldChampagne else GoldRoyal,
                                contentColor = EmeraldAbyss,
                                disabledContainerColor = EmeraldCardSurface,
                                disabledContentColor = MutedSage.copy(alpha = 0.4f)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("bid_button_${level.name.lowercase()}")
                        ) {
                            Text(
                                text = level.label,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { onSubmitBid(null) },
                        enabled = !isActionLoading,
                        border = BorderStroke(1.dp, EmeraldBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CreamText),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("bid_pass_button")
                    ) {
                        Text("Pass", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun TrumpSelectionModal(
    gameState: CourtPieceGameState,
    mySeatIndex: Int,
    isActionLoading: Boolean,
    onSelectTrump: (TrumpOption) -> Unit
) {
    val jokerEligible = gameState.jokerInFirstFiveSeatIndex == mySeatIndex
    val bidLabel = gameState.highestBid?.label ?: "Bid"

    Dialog(onDismissRequest = {}) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EmeraldDeep,
            border = BorderStroke(1.5.dp, GoldRoyal),
            shadowElevation = 16.dp,
            modifier = Modifier
                .widthIn(min = 340.dp, max = 460.dp)
                .testTag("trump_selection_modal")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Hidden trump",
                        tint = GoldChampagne
                    )
                    Text(
                        text = "Select Hidden Trump ($bidLabel)",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Only you see this trump until any eligible player reveals it when void in a led suit. Next, 3 more cards will be dealt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSage,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        TrumpOption.SPADES,
                        TrumpOption.HEARTS,
                        TrumpOption.DIAMONDS,
                        TrumpOption.CLUBS
                    ).forEach { option ->
                        val isRed = option.suit.isRed
                        Button(
                            onClick = { onSelectTrump(option) },
                            enabled = !isActionLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldCardSurface,
                                contentColor = if (isRed) Color(0xFFFF7B7B) else GoldChampagne
                            ),
                            border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .testTag("trump_option_${option.name.lowercase()}")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = option.suit.symbol,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (jokerEligible) {
                    Button(
                        onClick = { onSelectTrump(TrumpOption.JOKER) },
                        enabled = !isActionLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldRoyal,
                            contentColor = EmeraldAbyss
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("trump_option_joker")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = "Joker trump",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Joker Trump (Eligible — in First 5)",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                } else {
                    Text(
                        text = "Joker trump disabled (Joker was not in your initial 5 cards).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSage.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun NareshCourtPrivateModal(
    isActionLoading: Boolean,
    onDecide: (Boolean) -> Unit
) {
    Dialog(onDismissRequest = {}) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EmeraldDeep,
            border = BorderStroke(2.dp, GoldChampagne),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(min = 340.dp, max = 460.dp)
                .testTag("naresh_court_private_modal")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Private Joker Holder Choice",
                        tint = GoldChampagne
                    )
                    Text(
                        text = "Private Choice: Naresh Court",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Only you (holding the Joker) see this prompt.\n\n" +
                        "• You play alone for your team; your teammates become observers and cannot play cards this hand.\n" +
                        "• Opponents play normally for their team.\n" +
                        "• Cancels normal bid & trump (No Trump).\n" +
                        "• You must lead Trick 1 with the Joker — active players with Spades (♠) must follow Spades.\n" +
                        "• Value: 4 Courts (−4 on win, +8 on failure). You must win all 8 tricks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CreamText
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onDecide(false) },
                        enabled = !isActionLoading,
                        border = BorderStroke(1.dp, EmeraldBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CreamText),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("naresh_court_pass_button")
                    ) {
                        Text("Pass", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { onDecide(true) },
                        enabled = !isActionLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldRoyal,
                            contentColor = EmeraldAbyss
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("naresh_court_declare_button")
                    ) {
                        Text("Naresh Court", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
fun MidHandBidModal(
    gameState: CourtPieceGameState,
    isActionLoading: Boolean,
    onSubmitMidHandBid: (BidLevel?) -> Unit
) {
    val currentBid = gameState.finalBid ?: BidLevel.FIVE
    val validRaises = CourtPieceEngine.validMidHandRaises(gameState)

    Dialog(onDismissRequest = {}) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EmeraldDeep,
            border = BorderStroke(1.5.dp, GoldRoyal),
            shadowElevation = 16.dp,
            modifier = Modifier
                .widthIn(min = 320.dp, max = 440.dp)
                .testTag("mid_hand_bid_modal")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Mid-Hand Bid (3 Cards Left)",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldChampagne,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Current Bid: ${currentBid.label} (Need ${gameState.finalBidTarget} tricks • Currently A ${gameState.teamATricks} – ${gameState.teamBTricks} B). Raise to a higher bid or keep ${currentBid.label}?",
                    style = MaterialTheme.typography.bodySmall,
                    color = CreamText,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    validRaises.forEach { level ->
                        Button(
                            onClick = { onSubmitMidHandBid(level) },
                            enabled = !isActionLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldRoyal,
                                contentColor = EmeraldAbyss
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("mid_hand_raise_${level.name.lowercase()}")
                        ) {
                            Text("Raise ${level.label}", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { onSubmitMidHandBid(null) },
                        enabled = !isActionLoading,
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("mid_hand_pass_button")
                    ) {
                        Text("Pass", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun HandFinishedModal(
    gameState: CourtPieceGameState,
    canControlMatch: Boolean,
    isActionLoading: Boolean,
    onNextHand: () -> Unit,
    onNewMatch: () -> Unit,
    onReturnToLobby: () -> Unit
) {
    val summary = gameState.lastHandSummary
    val isMatchOver = gameState.phase == GamePhase.MATCH_OVER
    val winTeamLabel = if (gameState.winningTeam == 0) "TEAM A WINS MATCH" else "TEAM B WINS MATCH"

    val titleText = when {
        isMatchOver -> winTeamLabel
        summary?.outcome == HandOutcome.BID_SUCCEEDED -> "Hand #${gameState.handNumber}: Bid Succeeded"
        summary?.outcome == HandOutcome.BID_FAILED_EARLY -> "Hand #${gameState.handNumber}: Early Failure"
        summary?.outcome == HandOutcome.DISQUALIFIED_FINAL_JOKER -> "Hand #${gameState.handNumber}: Final Joker Disqualification"
        else -> "Hand #${gameState.handNumber}: Hand Complete"
    }

    Dialog(onDismissRequest = {}) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EmeraldDeep,
            border = BorderStroke(2.dp, if (isMatchOver) GoldChampagne else GoldRoyal),
            shadowElevation = 20.dp,
            modifier = Modifier
                .widthIn(min = 360.dp, max = 500.dp)
                .testTag("hand_finished_modal")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "Hand summary",
                        tint = if (summary?.outcome == HandOutcome.BID_SUCCEEDED || isMatchOver) GoldChampagne else StatusOffline
                    )
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = summary?.message?.ifBlank { gameState.statusMessage } ?: gameState.statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CreamText
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCardSurface,
                    border = BorderStroke(1.dp, EmeraldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Contract: ${summary?.bidLabel ?: "-"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldRoyal
                            )
                            Text(
                                text = "Tricks: A ${gameState.teamATricks} – ${gameState.teamBTricks} B",
                                style = MaterialTheme.typography.labelLarge,
                                color = CreamText
                            )
                        }
                        HorizontalDivider(color = EmeraldBorder)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Normal Penalties (/ 52)", style = MaterialTheme.typography.labelSmall, color = MutedSage)
                                Text(
                                    text = "Team A: ${gameState.normalPenaltyA}   |   Team B: ${gameState.normalPenaltyB}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CreamText,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Court Penalties", style = MaterialTheme.typography.labelSmall, color = MutedSage)
                                Text(
                                    text = "Team A: ${gameState.courtPenaltyA}   |   Team B: ${gameState.courtPenaltyB}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldChampagne,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onReturnToLobby,
                        enabled = !isActionLoading,
                        border = BorderStroke(1.dp, EmeraldBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CreamText),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hand_summary_lobby_button")
                    ) {
                        Text("Lobby")
                    }

                    if (canControlMatch) {
                        if (isMatchOver) {
                            Button(
                                onClick = onNewMatch,
                                enabled = !isActionLoading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldRoyal,
                                    contentColor = EmeraldAbyss
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                                    .testTag("new_match_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "New match", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play New Match", fontWeight = FontWeight.ExtraBold)
                            }
                        } else {
                            Button(
                                onClick = onNextHand,
                                enabled = !isActionLoading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldRoyal,
                                    contentColor = EmeraldAbyss
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                                    .testTag("next_hand_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Next hand", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Deal Next Hand", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldCardSurface,
                            border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text(
                                    text = if (isMatchOver) "Waiting for host..." else "Host deals next hand...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GoldChampagne,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DualScoreboardDialog(
    gameState: CourtPieceGameState,
    onDismiss: () -> Unit
) {
    val teamAPlayers = gameState.seats.filter { it.teamIndex == 0 }.sortedBy { it.seatIndex }
    val teamBPlayers = gameState.seats.filter { it.teamIndex == 1 }.sortedBy { it.seatIndex }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldDeep,
        titleContentColor = GoldChampagne,
        textContentColor = CreamText,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = "Scoreboard", tint = GoldRoyal)
                Text("Match Scoreboard • Hand #${gameState.handNumber} (${gameState.playerCount}P)")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Lower penalty is better. Reaching 52+ Normal Penalties loses the match. Court & Naresh Court penalties track separately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSage
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DualTeamScoreColumn(
                        teamTitle = "Team A",
                        normalPenalty = gameState.normalPenaltyA,
                        courtPenalty = gameState.courtPenaltyA,
                        tricks = gameState.teamATricks,
                        accent = TeamAGold,
                        players = teamAPlayers,
                        modifier = Modifier.weight(1f)
                    )
                    DualTeamScoreColumn(
                        teamTitle = "Team B",
                        normalPenalty = gameState.normalPenaltyB,
                        courtPenalty = gameState.courtPenaltyB,
                        tricks = gameState.teamBTricks,
                        accent = TeamBSilver,
                        players = teamBPlayers,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = GoldRoyal, contentColor = EmeraldAbyss)
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun DualTeamScoreColumn(
    teamTitle: String,
    normalPenalty: Int,
    courtPenalty: Int,
    tricks: Int,
    accent: Color,
    players: List<RoomSeat>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = EmeraldCardSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = teamTitle,
                style = MaterialTheme.typography.titleSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Normal: $normalPenalty / 52",
                style = MaterialTheme.typography.labelLarge,
                color = CreamText,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Court: $courtPenalty pts",
                style = MaterialTheme.typography.labelMedium,
                color = GoldChampagne,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Hand Tricks: $tricks",
                style = MaterialTheme.typography.labelSmall,
                color = StatusOnline
            )
            HorizontalDivider(color = EmeraldBorder)
            players.forEach { seat ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoyalAvatarBadge(
                        avatarIndex = seat.avatarIndex,
                        teamIndex = seat.teamIndex,
                        size = 18.dp
                    )
                    Text(
                        text = seat.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = CreamText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun RulebookReferenceDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldDeep,
        titleContentColor = GoldChampagne,
        textContentColor = CreamText,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.AutoStories, contentDescription = "Rulebook", tint = GoldRoyal)
                Text("Court Piece Complete Rules")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RuleSummarySection(
                    title = "1. Decks & Anticlockwise Dealing (5 + 3)",
                    body = "4P uses 32 cards (A–7 minus 7♠ + Joker). 6P uses 48 cards (A–3 minus 3♠ + Joker). Deal 5 cards anticlockwise, run normal auction, pick hidden trump, then deal 3 more cards."
                )
                RuleSummarySection(
                    title = "2. Auction & Hidden Trump",
                    body = "Bids: 5, 6, 7, Court (8). Must raise strictly; self-raise allowed; pass locks you out. All pass = same dealer redeals. Joker trump is allowed only if Joker was in your first 5 cards. Hidden trump has no power until an eligible player reveals it when void in the led suit."
                )
                RuleSummarySection(
                    title = "3. Normal Court Piece — Reveal & Joker Rules",
                    body = "• The Joker can be played in any trick except as the lead card.\n" +
                        "• If you reveal or declare Trump during a trick, you cannot play the Joker in that same trick (and must play the revealed trump suit if held).\n" +
                        "• Illegal Joker plays are blocked with an explanation message.\n" +
                        "• If Trick 8 leaves the Joker holder with only the Joker to lead, the hand disqualifies with 0 points."
                )
                RuleSummarySection(
                    title = "4. Naresh Court (Solo Hand)",
                    body = "After all 8 cards are dealt, the Joker holder privately chooses Naresh Court (No Trump, value 4 Courts: −4 on win, +8 on failure, must win all 8 tricks) or Pass:\n" +
                        "• The NC chooser plays alone for their team.\n" +
                        "• The NC chooser's teammates are observers and cannot play cards during that hand.\n" +
                        "• Opponents play normally for their own team.\n" +
                        "• Joker must be led on the first trick (takes priority over normal Joker restrictions).\n" +
                        "• When Joker is led on Trick 1, every other active player must play Spades (♠) if they have any Spades.\n" +
                        "• Active players without Spades may play any other suit."
                )
                RuleSummarySection(
                    title = "5. Mid-Hand Bidding, Early Failure & Penalties",
                    body = "At 3 cards left in a normal hand (< Court), the bidder may raise or pass. If tricks won + tricks left < target, early failure scores immediately once. Success subtracts from opponent penalty / transfers excess; failure adds 2×bid (or 2 Court / 8 NC) and transfers existing penalties. 52+ Normal Penalties loses the match."
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = GoldRoyal, contentColor = EmeraldAbyss)
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Close")
            }
        }
    )
}

@Composable
private fun RuleSummarySection(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = EmeraldFelt.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, EmeraldBorder)
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = GoldChampagne, fontWeight = FontWeight.Bold)
            Text(text = body, style = MaterialTheme.typography.bodySmall, color = CreamText)
        }
    }
}

@Composable
fun AudioSettingsDialog(
    settings: AudioSettings,
    onToggleMusic: (Boolean) -> Unit,
    onChangeMusicVolume: (Float) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onChangeSfxVolume: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EmeraldDeep,
            border = BorderStroke(1.5.dp, GoldRoyal),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(min = 320.dp, max = 440.dp)
                .testTag("audio_settings_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Audio Settings",
                        tint = GoldChampagne
                    )
                    Text(
                        text = "Table Audio Settings",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Background Music Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCardSurface,
                    border = BorderStroke(1.dp, EmeraldBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (settings.musicEnabled) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                                    contentDescription = "Background Music",
                                    tint = if (settings.musicEnabled) GoldChampagne else MutedSage,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Background Music",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CreamText,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Soft instrumental lounge loop",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSage
                                    )
                                }
                            }
                            Switch(
                                checked = settings.musicEnabled,
                                onCheckedChange = onToggleMusic,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = EmeraldAbyss,
                                    checkedTrackColor = GoldRoyal,
                                    uncheckedThumbColor = MutedSage,
                                    uncheckedTrackColor = EmeraldAbyss
                                ),
                                modifier = Modifier.testTag("music_toggle_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Vol",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage
                            )
                            Slider(
                                value = settings.musicVolume,
                                onValueChange = onChangeMusicVolume,
                                enabled = settings.musicEnabled,
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = GoldChampagne,
                                    activeTrackColor = GoldRoyal,
                                    inactiveTrackColor = EmeraldBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("music_volume_slider")
                            )
                            Text(
                                text = "${(settings.musicVolume * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.musicEnabled) GoldChampagne else MutedSage,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(34.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }

                // Sound Effects Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCardSurface,
                    border = BorderStroke(1.dp, EmeraldBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (settings.sfxEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                    contentDescription = "Sound Effects",
                                    tint = if (settings.sfxEnabled) GoldChampagne else MutedSage,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Sound Effects",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CreamText,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Cards, tricks, trump & match chimes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSage
                                    )
                                }
                            }
                            Switch(
                                checked = settings.sfxEnabled,
                                onCheckedChange = onToggleSfx,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = EmeraldAbyss,
                                    checkedTrackColor = GoldRoyal,
                                    uncheckedThumbColor = MutedSage,
                                    uncheckedTrackColor = EmeraldAbyss
                                ),
                                modifier = Modifier.testTag("sfx_toggle_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Vol",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage
                            )
                            Slider(
                                value = settings.sfxVolume,
                                onValueChange = onChangeSfxVolume,
                                enabled = settings.sfxEnabled,
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = GoldChampagne,
                                    activeTrackColor = GoldRoyal,
                                    inactiveTrackColor = EmeraldBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sfx_volume_slider")
                            )
                            Text(
                                text = "${(settings.sfxVolume * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.sfxEnabled) GoldChampagne else MutedSage,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(34.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldRoyal,
                        contentColor = EmeraldAbyss
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("audio_settings_close_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
