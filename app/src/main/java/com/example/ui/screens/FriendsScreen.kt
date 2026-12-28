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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.FriendEdge
import com.example.data.model.FriendRequest
import com.example.data.model.InviteKind
import com.example.data.model.PublicPlayerProfile
import com.example.data.model.ReportReason
import com.example.data.model.RoomInvite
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

@Composable
fun FriendsDialog(
    myProfile: PublicPlayerProfile?,
    friends: List<FriendEdge>,
    incomingRequests: List<FriendRequest>,
    incomingInvites: List<RoomInvite>,
    activePartyId: String?,
    onSendRequest: (String) -> Unit,
    onRespondRequest: (String, Boolean) -> Unit,
    onRespondInvite: (RoomInvite, Boolean) -> Unit,
    onInviteFriendToParty: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onBlockPlayer: (String, String) -> Unit,
    onReportPlayer: (String, ReportReason, String) -> Unit,
    onDismiss: () -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var addCodeInput by remember { mutableStateOf("") }
    var reportTarget by remember { mutableStateOf<FriendEdge?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldDeep,
        titleContentColor = GoldHighlight,
        textContentColor = CreamText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.People, contentDescription = "Friends", tint = GoldHighlight)
                Text("Friends & Invites")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Own Player ID card
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldCardSurface,
                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Your Player ID", style = MaterialTheme.typography.labelSmall, color = MutedSage)
                            Text(
                                text = myProfile?.playerCode?.ifBlank { "Sync pending..." } ?: "Sync pending...",
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldChampagne,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!myProfile?.playerCode.isNullOrBlank()) {
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(myProfile!!.playerCode)) },
                                modifier = Modifier.size(48.dp).testTag("copy_player_code_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Player ID", tint = GoldChampagne)
                            }
                        }
                    }
                }

                // Add Friend by NT-XXXXXX
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = addCodeInput,
                        onValueChange = { addCodeInput = it.uppercase().take(9) },
                        label = { Text("Add ID (NT-XXXXXX)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldRoyal,
                            unfocusedBorderColor = EmeraldBorder,
                            focusedTextColor = CreamText,
                            unfocusedTextColor = CreamText,
                            focusedLabelColor = GoldChampagne,
                            unfocusedLabelColor = MutedSage
                        ),
                        modifier = Modifier.weight(1f).testTag("add_friend_code_input")
                    )
                    Button(
                        onClick = {
                            onSendRequest(addCodeInput)
                            addCodeInput = ""
                        },
                        enabled = addCodeInput.length >= 6,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldRoyal, contentColor = EmeraldAbyss),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("send_friend_request_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Send friend request", modifier = Modifier.size(18.dp))
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (incomingInvites.isNotEmpty()) {
                        item {
                            Text("Game Invitations", style = MaterialTheme.typography.labelLarge, color = GoldHighlight)
                        }
                        items(incomingInvites, key = { it.id }) { inv ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldCardSurface,
                                border = BorderStroke(1.dp, GoldHighlight.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(inv.fromName, style = MaterialTheme.typography.labelMedium, color = GoldChampagne)
                                        Text(
                                            text = if (InviteKind.fromRaw(inv.kind) == InviteKind.PRIVATE_ROOM) {
                                                "Room ${inv.targetId} (${inv.playerCount}P)"
                                            } else {
                                                "Quick Match Party (${inv.playerCount}P)"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSage
                                        )
                                    }
                                    IconButton(onClick = { onRespondInvite(inv, true) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Filled.Check, contentDescription = "Accept invite", tint = StatusOnline)
                                    }
                                    IconButton(onClick = { onRespondInvite(inv, false) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Filled.Close, contentDescription = "Decline invite", tint = StatusReconnecting)
                                    }
                                }
                            }
                        }
                    }

                    if (incomingRequests.isNotEmpty()) {
                        item {
                            Text("Friend Requests", style = MaterialTheme.typography.labelLarge, color = GoldChampagne)
                        }
                        items(incomingRequests, key = { it.id }) { req ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldCardSurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(req.fromName, style = MaterialTheme.typography.labelMedium, color = CreamText)
                                        Text(req.fromPlayerCode, style = MaterialTheme.typography.labelSmall, color = MutedSage)
                                    }
                                    IconButton(onClick = { onRespondRequest(req.id, true) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Filled.Check, contentDescription = "Accept friend request", tint = StatusOnline)
                                    }
                                    IconButton(onClick = { onRespondRequest(req.id, false) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Filled.Close, contentDescription = "Reject friend request", tint = StatusReconnecting)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Friends (${friends.size})", style = MaterialTheme.typography.labelLarge, color = GoldChampagne)
                    }
                    if (friends.isEmpty()) {
                        item {
                            Text(
                                text = "No friends added yet. Share your Player ID or add a friend above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSage
                            )
                        }
                    } else {
                        items(friends, key = { it.friendUid }) { f ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldCardSurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(f.displayName, style = MaterialTheme.typography.labelMedium, color = CreamText)
                                        Text(
                                            text = if (f.online) "Online • ${f.currentMode}" else "Offline",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (f.online) StatusOnline else StatusOffline
                                        )
                                    }
                                    if (!activePartyId.isNullOrBlank()) {
                                        OutlinedButton(
                                            onClick = { onInviteFriendToParty(f.friendUid) },
                                            border = BorderStroke(1.dp, GoldRoyal),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Invite", color = GoldChampagne)
                                        }
                                        Spacer(Modifier.width(2.dp))
                                    }
                                    IconButton(
                                        onClick = { reportTarget = f },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Flag, contentDescription = "Report ${f.displayName}", tint = MutedSage, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onBlockPlayer(f.friendUid, f.displayName) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Block, contentDescription = "Block ${f.displayName}", tint = StatusReconnecting, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onRemoveFriend(f.friendUid) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove ${f.displayName}", tint = MutedSage, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Local build: symmetric friend lists & live presence require deployed rules and Cloud Functions.",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusReconnecting.copy(alpha = 0.9f)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Close", color = GoldChampagne, fontWeight = FontWeight.Bold)
            }
        }
    )

    reportTarget?.let { target ->
        var selectedReason by remember { mutableStateOf(ReportReason.ABUSE) }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            containerColor = EmeraldDeep,
            title = { Text("Report ${target.displayName}", color = GoldHighlight) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportReason.entries.take(3).forEach { reason ->
                        OutlinedButton(
                            onClick = { selectedReason = reason },
                            border = BorderStroke(1.dp, if (selectedReason == reason) GoldHighlight else EmeraldBorder),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(reason.label, color = if (selectedReason == reason) GoldChampagne else CreamText)
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(300) },
                        label = { Text("Optional notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportPlayer(target.friendUid, selectedReason, notes)
                        reportTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldRoyal, contentColor = EmeraldAbyss),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Submit Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { reportTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel", color = MutedSage)
                }
            }
        )
    }
}
