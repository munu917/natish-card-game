package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MatchParty
import com.example.data.model.MatchmakingConstants
import com.example.data.model.QuickMatchQueueEntry
import com.example.data.model.QueueStatus
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusReconnecting

@Composable
fun QuickMatchDialog(
    queueEntry: QuickMatchQueueEntry?,
    activeParty: MatchParty?,
    waitingSeconds: Int,
    isOnline: Boolean,
    isBusy: Boolean,
    onStartSearch: (Int) -> Unit,
    onCancelSearch: () -> Unit,
    onCreateParty: (Int) -> Unit,
    onLeaveParty: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFormat by rememberSaveable { mutableIntStateOf(activeParty?.playerCount ?: 4) }
    val isSearching = queueEntry != null && QueueStatus.fromRaw(queueEntry.status) == QueueStatus.SEARCHING
    val botFillCountdown = (MatchmakingConstants.DEFAULT_BOT_FILL_WAIT_SECONDS - waitingSeconds).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldDeep,
        titleContentColor = GoldHighlight,
        textContentColor = CreamText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Bolt, contentDescription = "Quick Match", tint = GoldHighlight)
                Text("Public Quick Match")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isOnline) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldCardSurface,
                        border = BorderStroke(1.dp, StatusReconnecting)
                    ) {
                        Text(
                            text = "Offline — reconnect to search for live players.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusReconnecting,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (isSearching) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldCardSurface,
                        border = BorderStroke(1.2.dp, GoldRoyal.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth().testTag("quick_match_searching_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(color = GoldRoyal, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                            Text(
                                text = "Searching ${queueEntry?.playerCount ?: selectedFormat}-Player Match...",
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldChampagne,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Waiting: ${waitingSeconds}s • Bot-fill in ${botFillCountdown}s",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CreamText
                            )
                            Text(
                                text = if (botFillCountdown == 0) {
                                    "Waiting for matchmaking service to fill empty seats with AI."
                                } else {
                                    "45s reconnect protection keeps active human players seated."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage
                            )
                        }
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(4, 6).forEach { count ->
                            val selected = selectedFormat == count
                            OutlinedButton(
                                onClick = { selectedFormat = count },
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) GoldHighlight else GoldRoyal.copy(alpha = 0.4f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) EmeraldCardSurface else EmeraldAbyss.copy(alpha = 0.4f),
                                    contentColor = if (selected) GoldChampagne else CreamText
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("quick_match_select_${count}p")
                            ) {
                                Text("${count}P Ranked", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Party status
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldCardSurface,
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Groups, contentDescription = "Party", tint = GoldChampagne, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (activeParty != null) {
                                        "Party (${activeParty.memberUids.size}/${MatchmakingConstants.maxPartySizeFor(activeParty.playerCount)})"
                                    } else {
                                        "Solo Queue (or form a party)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CreamText
                                )
                            }
                            if (activeParty != null) {
                                TextButton(onClick = onLeaveParty, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("Leave", color = StatusReconnecting)
                                }
                            } else {
                                TextButton(
                                    onClick = { onCreateParty(selectedFormat) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("create_party_button")
                                ) {
                                    Text("Party", color = GoldChampagne)
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.SmartToy, contentDescription = "Bot fill policy", tint = StatusOnline, modifier = Modifier.size(16.dp))
                        Text(
                            text = "One-Hand Ranked • Team win/loss decides RP sign, scaled by bid & play • Bot-fill at 30s (max Gold V).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSage
                        )
                    }
                }

                Text(
                    text = "Local build: live cross-player pairing requires Cloud Functions deployment on Blaze billing.",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusReconnecting.copy(alpha = 0.9f)
                )
            }
        },
        confirmButton = {
            if (isSearching) {
                Button(
                    onClick = onCancelSearch,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusReconnecting, contentColor = EmeraldAbyss),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("cancel_quick_match_button")
                ) {
                    Text("Cancel Queue", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = { onStartSearch(selectedFormat) },
                    enabled = !isBusy && isOnline,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldHighlight, contentColor = EmeraldAbyss),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("start_quick_match_button")
                ) {
                    Text("Find Match", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Close", color = MutedSage)
            }
        }
    )
}
