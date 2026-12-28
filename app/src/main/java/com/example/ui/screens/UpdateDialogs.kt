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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusReconnecting
import com.example.update.UpdateManifest
import com.example.update.UpdateUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun UpdateAvailableDialog(
    manifest: UpdateManifest,
    installedVersionName: String,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onLater,
        containerColor = EmeraldDeep,
        titleContentColor = GoldHighlight,
        textContentColor = CreamText,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = "Update available",
                    tint = GoldRoyal
                )
                Text(
                    text = "Update Available (v${manifest.versionName})",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Installed: v$installedVersionName  →  New: v${manifest.versionName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldRoyal,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldCardSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Release Notes",
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldChampagne,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = manifest.releaseNotes.ifBlank { "Bug fixes and improvements." },
                            style = MaterialTheme.typography.bodySmall,
                            color = CreamText
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = "Verified GitHub release",
                        tint = StatusOnline,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Downloads only from official GitHub Releases and verifies package & signature before installing.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSage
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldRoyal,
                    contentColor = EmeraldAbyss
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("update_now_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Update Now", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onLater,
                border = BorderStroke(1.dp, EmeraldBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CreamText),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("update_later_button")
            ) {
                Text("Later")
            }
        }
    )
}

@Composable
fun UpdateDownloadProgressDialog(
    uiState: UpdateUiState,
    onCancel: () -> Unit
) {
    Dialog(onDismissRequest = {}) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EmeraldDeep,
            border = BorderStroke(1.8.dp, GoldRoyal),
            shadowElevation = 16.dp,
            modifier = Modifier
                .widthIn(min = 320.dp, max = 440.dp)
                .testTag("update_progress_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isVerifying) Icons.Filled.Security else Icons.Filled.Download,
                        contentDescription = "Downloading update",
                        tint = GoldChampagne
                    )
                    Text(
                        text = if (uiState.isVerifying) {
                            "Verifying APK Signature..."
                        } else {
                            "Downloading Update v${uiState.availableManifest?.versionName.orEmpty()}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (uiState.isVerifying) {
                    LinearProgressIndicator(
                        color = GoldRoyal,
                        trackColor = EmeraldCardSurface,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Checking package name, version, and signing certificate...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSage
                    )
                } else {
                    val progress = uiState.downloadProgress
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = GoldRoyal,
                            trackColor = EmeraldCardSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_progress_bar")
                        )
                    } else {
                        LinearProgressIndicator(
                            color = GoldRoyal,
                            trackColor = EmeraldCardSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_progress_bar")
                        )
                    }

                    val downloadedMb = uiState.downloadedBytes / (1024.0 * 1024.0)
                    val progressText = when {
                        uiState.totalBytes > 0L -> {
                            val totalMb = uiState.totalBytes / (1024.0 * 1024.0)
                            val pct = ((progress ?: 0f) * 100f).roundToInt().coerceIn(0, 100)
                            String.format(Locale.US, "%d%%  (%.2f MB / %.2f MB)", pct, downloadedMb, totalMb)
                        }
                        uiState.downloadedBytes > 0L -> {
                            String.format(Locale.US, "%.2f MB downloaded", downloadedMb)
                        }
                        else -> "Connecting to GitHub... (0.00 MB)"
                    }
                    Text(
                        text = progressText,
                        style = MaterialTheme.typography.labelMedium,
                        color = CreamText,
                        modifier = Modifier.testTag("update_progress_text")
                    )
                }

                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, EmeraldBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CreamText),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("update_cancel_download_button")
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
fun InstallPermissionExplanationDialog(
    onOpenSettings: () -> Unit,
    onLater: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onLater,
        containerColor = EmeraldDeep,
        titleContentColor = GoldHighlight,
        textContentColor = CreamText,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Security, contentDescription = "Install permission", tint = GoldRoyal)
                Text("Allow App Update Install")
            }
        },
        text = {
            Text(
                text = "Your update APK is downloaded and verified. Because this update comes directly from GitHub Releases outside the Play Store, Android requires you to allow \"Install unknown apps\" for Natish Card Game once.\n\n" +
                    "Tap \"Allow in Settings\", turn on the toggle, then return to continue installing.",
                style = MaterialTheme.typography.bodySmall,
                color = CreamText
            )
        },
        confirmButton = {
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldRoyal,
                    contentColor = EmeraldAbyss
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("open_install_permission_settings_button")
            ) {
                Text("Allow in Settings", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onLater,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dismiss_install_permission_button")
            ) {
                Text("Later", color = MutedSage)
            }
        }
    )
}

@Composable
fun UpdateErrorDialog(
    message: String,
    onRetry: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldDeep,
        titleContentColor = StatusReconnecting,
        textContentColor = CreamText,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Info, contentDescription = "Update notice", tint = StatusReconnecting)
                Text("Update Could Not Complete")
            }
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = CreamText
            )
        },
        confirmButton = {
            if (onRetry != null) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldRoyal,
                        contentColor = EmeraldAbyss
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("update_retry_button")
                ) {
                    Text("Retry", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldRoyal,
                        contentColor = EmeraldAbyss
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("update_error_dismiss_button")
                ) {
                    Text("OK")
                }
            }
        },
        dismissButton = if (onRetry != null) {
            {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, EmeraldBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CreamText),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("update_error_dismiss_button")
                ) {
                    Text("Close")
                }
            }
        } else {
            null
        }
    )
}

@Composable
fun AppSettingsDialog(
    uiState: UpdateUiState,
    enableSelfUpdate: Boolean = true,
    onCheckForUpdates: () -> Unit,
    onOpenAvailableUpdate: () -> Unit,
    onSaveUpdateSettings: (repo: String, manifestUrl: String) -> Unit,
    onOpenRulesBook: () -> Unit,
    onOpenPrivacyPolicy: (() -> Unit)? = null,
    onDeleteAccount: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var repoInput by remember(uiState.settings.githubRepo) {
        mutableStateOf(uiState.settings.githubRepo)
    }
    var manifestUrlInput by remember(uiState.settings.customManifestUrl) {
        mutableStateOf(uiState.settings.customManifestUrl)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EmeraldDeep,
            border = BorderStroke(1.8.dp, GoldRoyal),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(min = 340.dp, max = 500.dp)
                .testTag("app_settings_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = GoldChampagne)
                        Text(
                            text = if (enableSelfUpdate) "App Settings & Updates" else "App Settings & Privacy",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldHighlight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "v${uiState.installedVersion.versionName} (${uiState.installedVersion.versionCode})",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusOnline,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // App Updates Card (GitHub self-updater in debug/GitHub builds; Store-managed in release)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCardSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (enableSelfUpdate) {
                            Text(
                                text = "Official GitHub APK Updates",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldChampagne,
                                fontWeight = FontWeight.Bold
                            )

                            uiState.lastStatusMessage?.let { status ->
                                Text(
                                    text = status,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (uiState.availableManifest != null) StatusOnline else MutedSage
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onCheckForUpdates,
                                    enabled = !uiState.isChecking && !uiState.isDownloading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldRoyal,
                                        contentColor = EmeraldAbyss
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("check_for_updates_button")
                                ) {
                                    if (uiState.isChecking) {
                                        CircularProgressIndicator(
                                            color = EmeraldAbyss,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Checking...")
                                    } else {
                                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Check for Updates", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                if (uiState.availableManifest != null) {
                                    OutlinedButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenAvailableUpdate()
                                        },
                                        border = BorderStroke(1.dp, GoldChampagne),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("view_available_update_button")
                                    ) {
                                        Text("Install v${uiState.availableManifest.versionName}")
                                    }
                                }
                            }

                            HorizontalDivider(color = EmeraldBorder)

                            OutlinedTextField(
                                value = repoInput,
                                onValueChange = { repoInput = it.take(120) },
                                label = { Text("GitHub Repository (owner/repo)") },
                                placeholder = { Text("e.g. username/natish-court-piece") },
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
                                    .testTag("update_github_repo_input")
                            )

                            OutlinedTextField(
                                value = manifestUrlInput,
                                onValueChange = { manifestUrlInput = it.take(260) },
                                label = { Text("Custom version.json URL (Optional)") },
                                placeholder = { Text("https://github.com/...") },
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
                                    .testTag("update_manifest_url_input")
                            )

                            OutlinedButton(
                                onClick = { onSaveUpdateSettings(repoInput, manifestUrlInput) },
                                border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("save_update_settings_button")
                            ) {
                                Text("Save GitHub Update Source", fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Text(
                                text = "Store Release Version",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldChampagne,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Installed v${uiState.installedVersion.versionName} (${uiState.installedVersion.versionCode}). Updates are delivered through the App Store.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSage
                            )
                        }
                    }
                }

                if (onOpenPrivacyPolicy != null || onDeleteAccount != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldCardSurface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Privacy & Account Management",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldChampagne,
                                fontWeight = FontWeight.Bold
                            )

                            if (onOpenPrivacyPolicy != null) {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenPrivacyPolicy()
                                    },
                                    border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_privacy_policy_button")
                                ) {
                                    Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Privacy Policy & Data Safety", fontWeight = FontWeight.SemiBold)
                                }
                            }

                            if (onDeleteAccount != null) {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onDeleteAccount()
                                    },
                                    border = BorderStroke(1.dp, com.example.ui.theme.StatusOffline.copy(alpha = 0.8f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = com.example.ui.theme.StatusOffline),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_delete_account_button")
                                ) {
                                    Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Delete Account & Data", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Rules Book & Close Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenRulesBook()
                        },
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldChampagne),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_open_rules_button")
                    ) {
                        Icon(Icons.Filled.AutoStories, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rules Book")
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
                            .testTag("settings_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
