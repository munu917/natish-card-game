package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.PrivacyTip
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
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

@Composable
fun PrivacyPolicyDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val privacyUrl = stringResource(id = R.string.privacy_policy_url)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EmeraldDeep,
            border = BorderStroke(1.8.dp, GoldRoyal),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(min = 340.dp, max = 520.dp)
                .testTag("privacy_policy_dialog")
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
                        imageVector = Icons.Filled.PrivacyTip,
                        contentDescription = "Privacy Policy",
                        tint = GoldChampagne
                    )
                    Text(
                        text = "Privacy Policy & Data Safety",
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldHighlight,
                        fontWeight = FontWeight.Bold
                    )
                }

                PrivacyInfoCard(
                    title = "Offline Guest Mode",
                    body = "Your guest display name and emblem are stored only on your device using Android DataStore. Offline matches against AI run locally without sending personal data to any server."
                )
                PrivacyInfoCard(
                    title = "Google Sign-In & Online Rooms",
                    body = "When you sign in with Google for online multiplayer, Firebase Authentication and Cloud Firestore store your user ID, display name, emblem choice, sign-in timestamps, and active room state."
                )
                PrivacyInfoCard(
                    title = "Live-Only Voice Chat",
                    body = "Microphone permission is requested only when you tap to turn on voice chat in an online room. Voice frames are relayed live via Firestore and are never permanently recorded or archived."
                )
                PrivacyInfoCard(
                    title = "Account & Data Deletion",
                    body = "Signed-in players can permanently delete their Firebase account, profile document, and room memberships anytime from Settings inside the Lobby."
                )

                Text(
                    text = "Full policy: $privacyUrl",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSage
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }
                        },
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_privacy_policy_url_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View Online")
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldRoyal,
                            contentColor = EmeraldAbyss
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("privacy_policy_close_button")
                    ) {
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyInfoCard(
    title: String,
    body: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EmeraldCardSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.38f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = GoldChampagne,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = CreamText
            )
        }
    }
}

@Composable
fun DeleteAccountConfirmDialog(
    isDeleting: Boolean,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        containerColor = EmeraldDeep,
        titleContentColor = StatusOffline,
        textContentColor = CreamText,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = "Delete account",
                    tint = StatusOffline
                )
                Text("Delete Account & Data?", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Text(
                text = "This permanently deletes your Natish profile, removes your saved stats and room memberships from Firebase, and clears your local guest preferences.\n\n" +
                    "You may be asked to verify your Google account once before deletion completes. This action cannot be undone.",
                style = MaterialTheme.typography.bodySmall,
                color = CreamText
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = !isDeleting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StatusOffline,
                    contentColor = CreamText
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_delete_account_button")
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        color = CreamText,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Deleting...")
                } else {
                    Text("Delete Forever", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("cancel_delete_account_button")
            ) {
                Text("Cancel", color = MutedSage)
            }
        }
    )
}
